package vn.neu.edu.social.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.VerificationStatus;
import vn.neu.edu.social.auth.repository.VerificationCodeRepository;

/**
 * Persists failed OTP verification attempts in a separate transaction so the outer transaction's
 * rollback on 400 Bad Request does not wipe out the brute-force counter.
 */
@Component
@RequiredArgsConstructor
public class VerificationAttemptRecorder {

    private final VerificationCodeRepository codeRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long codeId, int maxAttempts) {
        codeRepository.findById(codeId).ifPresent(vc -> {
            int next = vc.getAttempts() + 1;
            vc.setAttempts(next);
            if (next >= maxAttempts) {
                vc.setStatus(VerificationStatus.USED);
            }
        });
    }
}
