package vn.neu.edu.social.auth.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.neu.edu.social.auth.dto.ChangePasswordRequest;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.JwtService;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.mail.MailService;
import vn.neu.edu.social.common.realtime.WebSocketSessionRegistry;
import vn.neu.edu.social.profile.repository.MajorRepository;
import vn.neu.edu.social.profile.repository.ProfileRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock AccountRepository accountRepository;
    @Mock ProfileRepository profileRepository;
    @Mock MajorRepository majorRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock VerificationService verificationService;
    @Mock RegistrationPolicy registrationPolicy;
    @Mock WebSocketSessionRegistry sessionRegistry;
    @Mock MailService mailService;
    @InjectMocks AuthService authService;

    @Test
    void changePassword_success_updatesPasswordRevokesTokensAndSendsAlert() {
        Account account = new Account();
        account.setId(42L);
        account.setEmail("11223344@st.neu.edu.vn");
        account.setPasswordHash("old-hash");
        int initialVersion = account.getTokenVersion();

        when(accountRepository.findById(42L)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("oldPass123", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("new-hash");

        authService.changePassword(42L, new ChangePasswordRequest("oldPass123", "newPass123"));

        assertEquals("new-hash", account.getPasswordHash());
        assertEquals(initialVersion + 1, account.getTokenVersion());
        verify(sessionRegistry).disconnectAccount(42L);
        verify(mailService).sendPasswordChangedAlert(eq("11223344@st.neu.edu.vn"), any(LocalDateTime.class));
    }

    @Test
    void changePassword_wrongCurrentPassword_doesNotSendAlert() {
        Account account = new Account();
        account.setId(42L);
        account.setEmail("11223344@st.neu.edu.vn");
        account.setPasswordHash("old-hash");

        when(accountRepository.findById(42L)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("wrongPass", "old-hash")).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> authService.changePassword(42L, new ChangePasswordRequest("wrongPass", "newPass123")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(mailService);
        verifyNoInteractions(sessionRegistry);
    }

    @Test
    void changePassword_mailFailure_doesNotFailPasswordChange() {
        Account account = new Account();
        account.setId(42L);
        account.setEmail("11223344@st.neu.edu.vn");
        account.setPasswordHash("old-hash");

        when(accountRepository.findById(42L)).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("oldPass123", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("new-hash");
        doThrow(new RuntimeException("SMTP down"))
                .when(mailService).sendPasswordChangedAlert(eq("11223344@st.neu.edu.vn"), any(LocalDateTime.class));

        authService.changePassword(42L, new ChangePasswordRequest("oldPass123", "newPass123"));

        assertEquals("new-hash", account.getPasswordHash());
        verify(sessionRegistry).disconnectAccount(42L);
    }
}
