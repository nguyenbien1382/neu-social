package vn.neu.edu.social.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.neu.edu.social.auth.dto.*;
import vn.neu.edu.social.auth.entity.*;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.profile.entity.Major;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.entity.ProfileVisibility;
import vn.neu.edu.social.profile.repository.MajorRepository;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.auth.security.JwtService;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.mail.MailService;
import vn.neu.edu.social.common.realtime.WebSocketSessionRegistry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final AccountRepository accountRepository;
    private final ProfileRepository profileRepository;
    private final MajorRepository majorRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final VerificationService verificationService;
    private final RegistrationPolicy registrationPolicy;
    private final WebSocketSessionRegistry sessionRegistry;
    private final MailService mailService;

    private static final DateTimeFormatter UNTIL = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    @Transactional
    public void register(RegisterRequest req) {
        String email = normalize(req.email());
        if (accountRepository.existsByEmail(email)) {
            throw new AppException(HttpStatus.CONFLICT, "Email đã được đăng ký");
        }
        String studentCode = blankToNull(req.studentCode());
        registrationPolicy.check(email, studentCode);
        if (studentCode != null && profileRepository.existsByStudentCode(studentCode)) {
            throw new AppException(HttpStatus.CONFLICT, "Mã sinh viên đã được sử dụng");
        }
        Major major = req.majorId() == null ? null : majorRepository.findById(req.majorId())
                .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Chuyên ngành không tồn tại"));

        Account account = new Account();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(req.password()));
        accountRepository.save(account);

        Profile profile = new Profile();
        profile.setAccount(account);
        profile.setFullName(req.fullName().trim());
        profile.setStudentCode(studentCode);
        profile.setMajor(major);
        profile.setCohort(req.cohort());
        profileRepository.save(profile);

        verificationService.createAndSend(account, VerificationType.ACTIVATION);
    }

    @Transactional
    public void verify(VerifyRequest req) {
        Account account = accountRepository.findByEmail(normalize(req.email()))
                .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Mã xác thực không đúng hoặc đã hết hạn"));
        if (account.getStatus() != AccountStatus.INACTIVE) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tài khoản đã được kích hoạt");
        }
        verificationService.verify(account, VerificationType.ACTIVATION, req.code());
        account.setStatus(AccountStatus.ACTIVE);
    }

    @Transactional
    public void resendActivationCode(String email) {
        accountRepository.findByEmail(normalize(email))
                .filter(a -> a.getStatus() == AccountStatus.INACTIVE)
                .ifPresent(a -> verificationService.createAndSend(a, VerificationType.ACTIVATION));
    }

    @Transactional        // not read-only: an expired suspension is lifted here
    public AuthResponse login(LoginRequest req) {
        Account account = accountRepository.findByEmail(normalize(req.email()))
                .filter(a -> passwordEncoder.matches(req.password(), a.getPasswordHash()))
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng"));
        checkCanLogin(account);
        return buildAuthResponse(account);
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        Claims claims;
        Long accountId;
        try {
            claims = jwtService.parse(refreshToken);
            if (!"refresh".equals(claims.get("type", String.class))) {
                throw new AppException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn");
            }
            accountId = Long.valueOf(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn");
        }
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn"));
        Integer ver = claims.get("ver", Integer.class);
        if (ver == null ? account.getTokenVersion() != 0 : ver != account.getTokenVersion()) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn");
        }
        checkCanLogin(account);   // a locked account can no longer refresh
        return buildAuthResponse(account);
    }

    @Transactional
    public void forgotPassword(String email) {
        // Always succeeds, so nobody can use this endpoint to discover which emails exist
        accountRepository.findByEmail(normalize(email))
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                .ifPresent(a -> verificationService.createAndSend(a, VerificationType.RESET_PASSWORD));
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        Account account = accountRepository.findByEmail(normalize(req.email()))
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Mã xác thực không đúng hoặc đã hết hạn"));
        verificationService.verify(account, VerificationType.RESET_PASSWORD, req.code());
        account.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        account.revokeTokens();
        sessionRegistry.disconnectAccount(account.getId());
        sendPasswordChangedAlertAfterCommit(account.getEmail(), LocalDateTime.now());
    }

    /** Changing the password while logged in: the current password must be given again. */
    @Transactional
    public void changePassword(Long accountId, ChangePasswordRequest req) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        if (!passwordEncoder.matches(req.currentPassword(), account.getPasswordHash())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mật khẩu hiện tại không đúng");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mật khẩu mới phải khác mật khẩu hiện tại");
        }
        account.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        account.revokeTokens();
        sessionRegistry.disconnectAccount(account.getId());
        sendPasswordChangedAlertAfterCommit(account.getEmail(), LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        return toUserResponse(account);
    }

    // ---------- helpers ----------

    private void checkCanLogin(Account account) {
        if (account.getStatus() == AccountStatus.INACTIVE) {
            throw new AppException(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_ACTIVATED");
        }
        if (account.getStatus() == AccountStatus.DELETED) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng");
        }
        if (account.getStatus() == AccountStatus.LOCKED) {
            LocalDateTime until = account.getLockedUntil();
            if (until != null && !until.isAfter(LocalDateTime.now())) {
                // The suspension is over (SuspensionScheduler would lift it within a minute anyway)
                account.setStatus(AccountStatus.ACTIVE);
                account.setLockedUntil(null);
                return;
            }
            throw new AppException(HttpStatus.FORBIDDEN, until == null
                    ? "Tài khoản đã bị khóa"
                    : "Tài khoản bị tạm khóa đến " + until.format(UNTIL));
        }
    }

    private AuthResponse buildAuthResponse(Account account) {
        return new AuthResponse(
                jwtService.generateAccessToken(account),
                jwtService.generateRefreshToken(account),
                toUserResponse(account));
    }

    private UserResponse toUserResponse(Account account) {
        Profile profile = profileRepository.findById(account.getId()).orElse(null);
        return new UserResponse(
                account.getId(),
                account.getEmail(),
                account.getRole().name(),
                profile != null ? profile.getFullName() : null,
                profile != null ? profile.getAvatarUrl() : null);
    }

    private String normalize(String email) {
        return email.trim().toLowerCase();
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private void sendPasswordChangedAlertAfterCommit(String email, LocalDateTime changedAt) {
        Runnable send = () -> {
            try {
                mailService.sendPasswordChangedAlert(email, changedAt);
            } catch (Exception e) {
                log.error("Failed to send password changed alert email to {}", email, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}

