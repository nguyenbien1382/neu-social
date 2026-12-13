package vn.neu.edu.social.file.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;

import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @Mock StoredFileRepository fileRepository;
    @Mock AccountRepository accountRepository;
    @TempDir Path tempDir;

    private FileStorageService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new FileStorageService(fileRepository, accountRepository);
        ReflectionTestUtils.setField(service, "uploadDir", tempDir.toString());
        ReflectionTestUtils.setField(service, "signingSecret",
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));
        service.init();
    }

    @Test
    void truncatePreservingExtension_preventsExtensionSpoofing() {
        String craftedPdfSpoof = "a".repeat(251) + ".pdf.txt";
        String out = FileStorageService.truncatePreservingExtension(craftedPdfSpoof, "txt", 255);

        assertTrue(out.length() <= 255);
        assertTrue(out.endsWith(".txt"));

        String craftedHtmlSpoof = "a".repeat(250) + ".html.txt";
        String outHtml = FileStorageService.truncatePreservingExtension(craftedHtmlSpoof, "txt", 255);
        assertTrue(outHtml.length() <= 255);
        assertTrue(outHtml.endsWith(".txt"));
    }

    @Test
    void store_rejectsPngBytesWithJpgExtension() {
        byte[] pngHeader = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        MockMultipartFile file = new MockMultipartFile("file", "fake.jpg", "image/jpeg", pngHeader);

        AppException ex = assertThrows(AppException.class, () -> service.store(file, 1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void store_rejectsNonZipBytesWithDocxExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "fake.docx", "application/octet-stream",
                "plain text not a zip".getBytes());

        AppException ex = assertThrows(AppException.class, () -> service.store(file, 1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void store_acceptsValidPngWithMatchingExtension() {
        byte[] pngHeader = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        MockMultipartFile file = new MockMultipartFile("file", "valid.png", "image/png", pngHeader);
        when(accountRepository.getReferenceById(1L)).thenReturn(new Account());
        when(fileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StoredFile stored = service.store(file, 1L);

        assertEquals("valid.png", stored.getOriginalName());
        assertTrue(stored.getStoragePath().endsWith(".png"));
    }
}
