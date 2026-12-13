package vn.neu.edu.social.file.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.file.dto.FileResponse;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.service.FileAccessService;
import vn.neu.edu.social.file.service.FileStorageService;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;
    private final FileAccessService fileAccessService;


    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FileResponse> upload(@RequestParam("file") MultipartFile file,
                                            @AuthenticationPrincipal AuthUser user) {
        StoredFile f = fileStorageService.store(file, user.id());
        return ApiResponse.ok(new FileResponse(f.getId(), fileStorageService.publicUrl(f),
                f.getOriginalName(), f.getFileType().name(), f.getSize()));
    }

    /**
     * inline=true asks the browser to show the file instead of saving it (the PDF preview). Only PDFs
     * are sent inline: other types could run in the page (HTML, SVG...), so they are always attachments.
     */
    @GetMapping("/{id:\\d+}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                                             @RequestParam(defaultValue = "false") boolean inline) {
        StoredFile f = fileAccessService.requireReadable(id, user);
        Resource resource = fileStorageService.loadAsResource(f);
        // Derive Content-Type and inline eligibility from the server-validated storagePath, not user filename
        MediaType type = MediaTypeFactory.getMediaType(f.getStoragePath()).orElse(MediaType.APPLICATION_OCTET_STREAM);
        boolean showInline = inline && MediaType.APPLICATION_PDF.equalsTypeAndSubtype(type);

        return ResponseEntity.ok()
                .contentType(type)
                .contentLength(f.getSize())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        (showInline ? ContentDisposition.inline() : ContentDisposition.attachment())
                                .filename(f.getOriginalName(), StandardCharsets.UTF_8)
                                .build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }

}
