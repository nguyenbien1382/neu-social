package vn.neu.edu.social.auth.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.VerificationCode;
import vn.neu.edu.social.auth.entity.VerificationStatus;
import vn.neu.edu.social.auth.entity.VerificationType;
import vn.neu.edu.social.auth.repository.VerificationCodeRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.mail.MailService;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VerificationServiceTest {

    @Mock VerificationCodeRepository codeRepository;
    @Mock VerificationAttemptRecorder attemptRecorder;
    @Mock PasswordEncoder passwordEncoder;
    @Mock MailService mailService;
    @InjectMocks VerificationService service;

    @Test
    void verify_wrongCode_recordsFailedAttempt() {
        Account a = new Account();
        a.setId(1L);
        VerificationCode vc = new VerificationCode();
        vc.setId(10L);
        vc.setCodeHash("hash");
        vc.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(codeRepository.findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
                1L, VerificationType.ACTIVATION, VerificationStatus.UNUSED)).thenReturn(Optional.of(vc));
        when(passwordEncoder.matches("000000", "hash")).thenReturn(false);

        AppException e = assertThrows(AppException.class,
                () -> service.verify(a, VerificationType.ACTIVATION, "000000"));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        verify(attemptRecorder).recordFailure(10L, VerificationService.MAX_ATTEMPTS);
    }

    @Test
    void verify_whenConcurrentConsumeFails_throwsBadRequest() {
        Account a = new Account();
        a.setId(1L);
        VerificationCode vc = new VerificationCode();
        vc.setId(10L);
        vc.setCodeHash("hash");
        vc.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(codeRepository.findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
                1L, VerificationType.ACTIVATION, VerificationStatus.UNUSED)).thenReturn(Optional.of(vc));
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(codeRepository.consumeIfValid(org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.eq(VerificationService.MAX_ATTEMPTS),
                org.mockito.ArgumentMatchers.any())).thenReturn(0);

        AppException e = assertThrows(AppException.class,
                () -> service.verify(a, VerificationType.ACTIVATION, "123456"));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void createAndSend_withinCooldown_skipsDuplicateEmail() {
        Account a = new Account();
        a.setId(1L);
        a.setEmail("11223344@st.neu.edu.vn");
        VerificationCode recent = new VerificationCode();
        recent.setStatus(VerificationStatus.USED);
        recent.setCreatedAt(LocalDateTime.now().minusSeconds(10));
        when(codeRepository.findFirstByAccountIdAndTypeOrderByCreatedAtDesc(
                1L, VerificationType.RESET_PASSWORD)).thenReturn(Optional.of(recent));

        service.createAndSend(a, VerificationType.RESET_PASSWORD);

        verifyNoInteractions(mailService);
    }
}
