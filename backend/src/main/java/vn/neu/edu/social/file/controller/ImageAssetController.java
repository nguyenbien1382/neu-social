package vn.neu.edu.social.file.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;
import vn.neu.edu.social.file.service.FileStorageService;

import java.util.concurrent.TimeUnit;

/**
 * Serves uploaded images under /uploads/images/... with access control:
 * - Public avatar assets (public_asset = true) are served directly.
 * - All other images (posts, comments, private chats, groups) require a valid, unexpired HMAC signature.
 */
@RestController
@RequiredArgsConstructor
public class ImageAssetController {

    private final StoredFileRepository fileRepository;
    private final FileStorageService fileStorageService;

    @GetMapping("/uploads/images/{year:\\d{4}}/{month:\\d{2}}/{filename:[a-zA-Z0-9._-]+}")
    public ResponseEntity<Resource> serveImage(@PathVariable String year,
                                               @PathVariable String month,
                                               @PathVariable String filename,
                                               @RequestParam(required = false) Long exp,
                                               @RequestParam(required = false) String sig) {
        String storagePath = "images/" + year + "/" + month + "/" + filename;
        StoredFile f = fileRepository.findByStoragePath(storagePath)
                .filter(file -> file.getFileType() == FileType.IMAGE)
                .orElseThrow(this::notFound);

        if (!f.isPublicAsset() && !fileStorageService.verifyImageSignature(storagePath, exp, sig)) {
            throw notFound();
        }

        Resource resource = fileStorageService.loadAsResource(f);
        MediaType type = MediaTypeFactory.getMediaType(filename).orElse(MediaType.APPLICATION_OCTET_STREAM);
        CacheControl cache = f.isPublicAsset()
                ? CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic()
                : CacheControl.maxAge(30, TimeUnit.MINUTES).cachePrivate();

        return ResponseEntity.ok()
                .contentType(type)
                .contentLength(f.getSize())
                .cacheControl(cache)
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Tệp không tồn tại");
    }
}
