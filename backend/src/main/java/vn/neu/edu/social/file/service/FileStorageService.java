package vn.neu.edu.social.file.service;

import io.jsonwebtoken.io.Decoders;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_DOCUMENT_BYTES = 50L * 1024 * 1024;
    private static final long SIGNED_IMAGE_TTL_SECONDS = 3600L;
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final Set<String> DOCUMENT_EXT =
            Set.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "zip");
    private static final Set<String> ZIP_BASED_EXT = Set.of("zip", "docx", "xlsx", "pptx");

    private final StoredFileRepository fileRepository;
    private final AccountRepository accountRepository;

    @Value("${app.upload-dir}")
    private String uploadDir;
    @Value("${app.jwt.secret}")
    private String signingSecret;
    private Path root;
    private byte[] signingKeyBytes;

    @PostConstruct
    void init() throws IOException {
        root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
        signingKeyBytes = Decoders.BASE64.decode(signingSecret);
    }

    @Transactional
    public StoredFile store(MultipartFile file, Long uploaderId) {
        if (file == null || file.isEmpty()) {
            throw bad("Vui lòng chọn tệp");
        }
        String original = StringUtils.getFilename(StringUtils.cleanPath(
                Objects.requireNonNullElse(file.getOriginalFilename(), "file")));
        if (original == null || original.isBlank()) {
            throw bad("Tên tệp không hợp lệ");
        }
        String ext = Objects.requireNonNullElse(StringUtils.getFilenameExtension(original), "").toLowerCase();

        FileType type;
        if (IMAGE_EXT.contains(ext)) type = FileType.IMAGE;
        else if (DOCUMENT_EXT.contains(ext)) type = FileType.DOCUMENT;
        else throw bad("Định dạng tệp không được hỗ trợ");

        long limit = (type == FileType.IMAGE) ? MAX_IMAGE_BYTES : MAX_DOCUMENT_BYTES;
        if (file.getSize() > limit) {
            throw bad("Tệp vượt quá dung lượng cho phép (" + limit / 1024 / 1024 + " MB)");
        }
        if (type == FileType.IMAGE && !looksLikeImage(file, ext)) {
            throw bad("Tệp không phải là ảnh hợp lệ");
        }
        if ("pdf".equals(ext) && !looksLikePdf(file)) {
            throw bad("Tệp không phải là PDF hợp lệ");
        }
        if (ZIP_BASED_EXT.contains(ext) && !looksLikeZip(file)) {
            throw bad("Tệp không đúng định dạng cho phép");
        }

        LocalDate today = LocalDate.now();
        String folder = (type == FileType.IMAGE) ? "images" : "documents";
        String relative = "%s/%d/%02d/%s.%s".formatted(
                folder, today.getYear(), today.getMonthValue(), UUID.randomUUID(), ext);
        Path target = root.resolve(relative).normalize();

        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ex) {
                log.warn("Failed to clean up partial upload {}", target, ex);
            }
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu tệp");
        }

        // Remove the written file if the DB transaction rolls back so disk does not leak orphans
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        try {
                            Files.deleteIfExists(target);
                        } catch (IOException ex) {
                            log.warn("Failed to clean up rolled-back file {}", target, ex);
                        }
                    }
                }
            });
        }

        StoredFile stored = new StoredFile();
        stored.setUploader(accountRepository.getReferenceById(uploaderId));
        stored.setOriginalName(truncatePreservingExtension(original, ext, 255));
        stored.setStoragePath(relative);
        stored.setFileType(type);
        stored.setSize(file.getSize());
        return fileRepository.save(stored);
    }

    /** Used by profile (avatar) now, and by posts and messages later. */
    @Transactional(readOnly = true)
    public StoredFile getOwnedImage(Long fileId, Long accountId) {
        StoredFile f = fileRepository.findById(fileId)
                .orElseThrow(() -> bad("Tệp không tồn tại"));
        if (!f.getUploader().getId().equals(accountId) || f.getFileType() != FileType.IMAGE) {
            throw bad("Ảnh không hợp lệ");
        }
        return f;
    }

    /** Marks an owned image as a public avatar and returns its permanent unsigned URL. */
    @Transactional
    public String publishAvatar(Long fileId, Long accountId) {
        StoredFile f = getOwnedImage(fileId, accountId);
        if (!f.isPublicAsset() && fileRepository.isAttachedToContent(f.getId())) {
            throw bad("Ảnh đã được đính kèm trong nội dung khác, vui lòng tải ảnh đại diện mới");
        }
        f.setPublicAsset(true);
        return "/uploads/" + f.getStoragePath();
    }

    /**
     * Revokes public_asset when an old avatar URL is no longer referenced by any profile,
     * active/locked group, or conversation (call after updating/clearing the owner's avatarUrl).
     */
    @Transactional
    public void unpublishAvatar(String oldAvatarUrl) {
        if (oldAvatarUrl == null || !oldAvatarUrl.startsWith("/uploads/")) return;
        String storagePath = oldAvatarUrl.substring("/uploads/".length());
        fileRepository.flush();
        if (!fileRepository.isAvatarUrlInUse(oldAvatarUrl)) {
            fileRepository.findByStoragePath(storagePath).ifPresent(f -> f.setPublicAsset(false));
        }
    }

    public String publicUrl(StoredFile f) {
        if (f.getFileType() != FileType.IMAGE) {
            return "/api/files/" + f.getId() + "/download";
        }
        if (f.isPublicAsset()) {
            return "/uploads/" + f.getStoragePath();
        }
        long exp = Instant.now().getEpochSecond() + SIGNED_IMAGE_TTL_SECONDS;
        String sig = sign(f.getStoragePath() + "|" + exp);
        return "/uploads/" + f.getStoragePath() + "?exp=" + exp + "&sig=" + sig;
    }

    public boolean verifyImageSignature(String storagePath, Long exp, String sig) {
        if (storagePath == null || exp == null || sig == null || sig.isBlank()) return false;
        if (exp < Instant.now().getEpochSecond()) return false;
        String expected = sign(storagePath + "|" + exp);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sig.getBytes(StandardCharsets.UTF_8));
    }

    /** Files for a post: all must exist and belong to the user. Returned in the requested order. */
    @Transactional(readOnly = true)
    public List<StoredFile> getOwnedFiles(List<Long> ids, Long accountId) {
        if (ids.isEmpty()) return List.of();
        Map<Long, StoredFile> byId = fileRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(StoredFile::getId, f -> f));
        if (byId.size() != ids.size()
                || byId.values().stream().anyMatch(f -> !f.getUploader().getId().equals(accountId))) {
            throw bad("Tệp đính kèm không hợp lệ");
        }
        return ids.stream().map(byId::get).toList();
    }

    public Resource loadAsResource(StoredFile f) {
        Path path = root.resolve(f.getStoragePath()).normalize();
        if (!path.startsWith(root) || !Files.exists(path)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Tệp không tồn tại");
        }
        return new FileSystemResource(path);
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKeyBytes, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign image URL", e);
        }
    }

    /** Checks the magic bytes strictly against the declared image extension. */
    private boolean looksLikeImage(MultipartFile file, String ext) {
        try (InputStream in = file.getInputStream()) {
            byte[] h = in.readNBytes(12);
            if (h.length < 12) return false;
            return switch (ext) {
                case "jpg", "jpeg" -> (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
                case "png" -> (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                        && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A;
                case "gif" -> h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8'
                        && (h[4] == '7' || h[4] == '9') && h[5] == 'a';
                case "webp" -> h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                        && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
                default -> false;
            };
        } catch (IOException e) {
            return false;
        }
    }

    private boolean looksLikePdf(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] h = in.readNBytes(5);
            return h.length >= 5 && h[0] == '%' && h[1] == 'P' && h[2] == 'D' && h[3] == 'F' && h[4] == '-';
        } catch (IOException e) {
            return false;
        }
    }

    private boolean looksLikeZip(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] h = in.readNBytes(4);
            return h.length >= 4 && h[0] == 0x50 && h[1] == 0x4B
                    && ((h[2] == 0x03 && h[3] == 0x04)
                    || (h[2] == 0x05 && h[3] == 0x06)
                    || (h[2] == 0x07 && h[3] == 0x08));
        } catch (IOException e) {
            return false;
        }
    }

    static String truncatePreservingExtension(String original, String ext, int maxLen) {
        if (original.length() <= maxLen) return original;
        String suffix = "." + ext;
        int baseMax = Math.max(1, maxLen - suffix.length());
        int dot = original.lastIndexOf('.');
        String base = dot > 0 ? original.substring(0, dot) : original;
        if (base.length() > baseMax) base = base.substring(0, baseMax);
        return base + suffix;
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}