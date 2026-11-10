package vn.neu.edu.social.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.*;
import vn.neu.edu.social.auth.repository.VerificationCodeRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.mail.MailService;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class VerificationService {

    private final VerificationCodeRepository codeRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.verification.code-minutes}")
    private int codeMinutes;

    public void createAndSend(Account account, VerificationType type) {
        // Invalidate older unused codes of the same type
        codeRepository.findByAccountIdAndTypeAndStatus(account.getId(), type, VerificationStatus.UNUSED)
                .forEach(c -> c.setStatus(VerificationStatus.USED));

        String code = String.format("%06d", random.nextInt(1_000_000));

        VerificationCode vc = new VerificationCode();
        vc.setAccount(account);
        vc.setCodeHash(passwordEncoder.encode(code));
        vc.setType(type);
        vc.setExpiresAt(LocalDateTime.now().plusMinutes(codeMinutes));
        codeRepository.save(vc);

        String subject = (type == VerificationType.ACTIVATION)
                ? "Kích hoạt tài khoản NEU Social"
                : "Đặt lại mật khẩu NEU Social";
        mailService.sendCode(account.getEmail(), subject, code, codeMinutes);
    }

    public void verify(Account account, VerificationType type, String code) {
        VerificationCode vc = codeRepository
                .findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
                        account.getId(), type, VerificationStatus.UNUSED)
                .orElseThrow(this::invalidCode);

        if (vc.getExpiresAt().isBefore(LocalDateTime.now())
                || !passwordEncoder.matches(code, vc.getCodeHash())) {
            throw invalidCode();
        }
        vc.setStatus(VerificationStatus.USED);
    }

    private AppException invalidCode() {
        return new AppException(HttpStatus.BAD_REQUEST, "Mã xác thực không đúng hoặc đã hết hạn");
    }
}

