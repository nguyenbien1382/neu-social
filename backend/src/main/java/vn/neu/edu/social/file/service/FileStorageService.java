package vn.neu.edu.social.file.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FileStorageService {

    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_DOCUMENT_BYTES = 50L * 1024 * 1024;
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final Set<String> DOCUMENT_EXT =
            Set.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "zip");

    private final StoredFileRepository fileRepository;
    private final AccountRepository accountRepository;

    @Value("${app.upload-dir}")
    private String uploadDir;
    private Path root;

    @PostConstruct
    void init() throws IOException {
        root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    @Transactional
    public StoredFile store(MultipartFile file, Long uploaderId) {
        if (file == null || file.isEmpty()) {
            throw bad("Vui lòng chọn tệp");
        }
        String original = StringUtils.getFilename(StringUtils.cleanPath(
                Objects.requireNonNullElse(file.getOriginalFilename(), "file")));
        String ext = Objects.requireNonNullElse(StringUtils.getFilenameExtension(original), "").toLowerCase();

        FileType type;
        if (IMAGE_EXT.contains(ext)) type = FileType.IMAGE;
        else if (DOCUMENT_EXT.contains(ext)) type = FileType.DOCUMENT;
        else throw bad("Định dạng tệp không được hỗ trợ");

        long limit = (type == FileType.IMAGE) ? MAX_IMAGE_BYTES : MAX_DOCUMENT_BYTES;
        if (file.getSize() > limit) {
            throw bad("Tệp vượt quá dung lượng cho phép (" + limit / 1024 / 1024 + " MB)");
        }
        if (type == FileType.IMAGE && !looksLikeImage(file)) {
            throw bad("Tệp không phải là ảnh hợp lệ");
        }

        LocalDate today = LocalDate.now();
        String folder = (type == FileType.IMAGE) ? "images" : "documents";
        String relative = "%s/%d/%02d/%s.%s".formatted(
                folder, today.getYear(), today.getMonthValue(), UUID.randomUUID(), ext);
        // old: String relative = "%d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(), UUID.randomUUID(), ext);
        Path target = root.resolve(relative).normalize();

        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu tệp");
        }

        StoredFile stored = new StoredFile();
        stored.setUploader(accountRepository.getReferenceById(uploaderId));
        stored.setOriginalName(original.length() > 255 ? original.substring(0, 255) : original);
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

    public String publicUrl(StoredFile f) {
        // old: return "/uploads/" + f.getStoragePath();
        return (f.getFileType() == FileType.IMAGE)
                ? "/uploads/" + f.getStoragePath()                 // /uploads/images/2026/11/....png
                : "/api/files/" + f.getId() + "/download";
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

    // Checks the first bytes (the "magic number") of JPG, PNG, GIF and WEBP
    private boolean looksLikeImage(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] h = in.readNBytes(12);
            if (h.length < 12) return false;
            boolean jpg = (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8;
            boolean png = (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
            boolean gif = h[0] == 'G' && h[1] == 'I' && h[2] == 'F';
            boolean webp = h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            return jpg || png || gif || webp;
        } catch (IOException e) {
            return false;
        }
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}