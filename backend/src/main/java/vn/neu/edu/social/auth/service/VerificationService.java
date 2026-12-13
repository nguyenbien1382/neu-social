package vn.neu.edu.social.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.neu.edu.social.auth.entity.*;
import vn.neu.edu.social.auth.repository.VerificationCodeRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.mail.MailService;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class VerificationService {

    static final int MAX_ATTEMPTS = 5;
    static final int RESEND_COOLDOWN_SECONDS = 60;

    private final VerificationCodeRepository codeRepository;
    private final VerificationAttemptRecorder attemptRecorder;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.verification.code-minutes}")
    private int codeMinutes;

    @Transactional
    public void createAndSend(Account account, VerificationType type) {
        LocalDateTime now = LocalDateTime.now();
        // Prevent email bombing while keeping forgot-password / resend responses uniform
        // (checks latest code regardless of status so exhausting attempts cannot bypass cooldown)
        boolean inCooldown = codeRepository
                .findFirstByAccountIdAndTypeOrderByCreatedAtDesc(account.getId(), type)
                .filter(c -> c.getCreatedAt() != null
                        && c.getCreatedAt().isAfter(now.minusSeconds(RESEND_COOLDOWN_SECONDS)))
                .isPresent();
        if (inCooldown) {
            return;
        }

        // Invalidate older unused codes of the same type
        codeRepository.findByAccountIdAndTypeAndStatus(account.getId(), type, VerificationStatus.UNUSED)
                .forEach(c -> c.setStatus(VerificationStatus.USED));

        String code = String.format("%06d", random.nextInt(1_000_000));

        VerificationCode vc = new VerificationCode();
        vc.setAccount(account);
        vc.setCodeHash(passwordEncoder.encode(code));
        vc.setType(type);
        vc.setExpiresAt(now.plusMinutes(codeMinutes));
        codeRepository.save(vc);

        String email = account.getEmail();
        String subject = (type == VerificationType.ACTIVATION)
                ? "Kích hoạt tài khoản NEU Social"
                : "Đặt lại mật khẩu NEU Social";
        int minutes = codeMinutes;

        Runnable send = () -> {
            try {
                mailService.sendCode(email, subject, code, minutes);
            } catch (Exception e) {
                log.error("Failed to send verification email to {}", email, e);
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

    @Transactional
    public void verify(Account account, VerificationType type, String code) {
        VerificationCode vc = codeRepository
                .findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
                        account.getId(), type, VerificationStatus.UNUSED)
                .orElseThrow(this::invalidCode);

        LocalDateTime now = LocalDateTime.now();
        if (vc.getAttempts() >= MAX_ATTEMPTS || vc.getExpiresAt().isBefore(now)) {
            attemptRecorder.recordFailure(vc.getId(), MAX_ATTEMPTS);
            throw invalidCode();
        }
        if (!passwordEncoder.matches(code, vc.getCodeHash())) {
            attemptRecorder.recordFailure(vc.getId(), MAX_ATTEMPTS);
            throw invalidCode();
        }
        if (codeRepository.consumeIfValid(vc.getId(), MAX_ATTEMPTS, now) == 0) {
            throw invalidCode();
        }
        vc.setStatus(VerificationStatus.USED);
    }

    private AppException invalidCode() {
        return new AppException(HttpStatus.BAD_REQUEST, "Mã xác thực không đúng hoặc đã hết hạn");
    }
}

