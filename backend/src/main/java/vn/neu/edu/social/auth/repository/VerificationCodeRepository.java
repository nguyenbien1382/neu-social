package vn.neu.edu.social.auth.repository;

import vn.neu.edu.social.auth.entity.VerificationStatus;
import vn.neu.edu.social.auth.entity.VerificationType;
import vn.neu.edu.social.auth.entity.VerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {
    List<VerificationCode> findByAccountIdAndTypeAndStatus(
            Long accountId, VerificationType type, VerificationStatus status);

    Optional<VerificationCode> findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
            Long accountId, VerificationType type, VerificationStatus status);

    Optional<VerificationCode> findFirstByAccountIdAndTypeOrderByCreatedAtDesc(
            Long accountId, VerificationType type);

    /** Atomic brute-force counter increment so concurrent bad guesses cannot share attempts. */
    @Modifying
    @Query("""
           update VerificationCode vc
           set vc.attempts = vc.attempts + 1,
               vc.status = case when vc.attempts + 1 >= :maxAttempts
                                then vn.neu.edu.social.auth.entity.VerificationStatus.USED
                                else vc.status end
           where vc.id = :id
             and vc.status = vn.neu.edu.social.auth.entity.VerificationStatus.UNUSED
           """)
    int recordFailedAttempt(@Param("id") Long id, @Param("maxAttempts") int maxAttempts);

    /** Atomically consumes an unused, unexpired OTP below maxAttempts (returns 0 on race/exhausted). */
    @Modifying
    @Query("""
           update VerificationCode vc
           set vc.status = vn.neu.edu.social.auth.entity.VerificationStatus.USED
           where vc.id = :id
             and vc.status = vn.neu.edu.social.auth.entity.VerificationStatus.UNUSED
             and vc.attempts < :maxAttempts
             and vc.expiresAt >= :now
           """)
    int consumeIfValid(@Param("id") Long id, @Param("maxAttempts") int maxAttempts,
                       @Param("now") LocalDateTime now);
}

