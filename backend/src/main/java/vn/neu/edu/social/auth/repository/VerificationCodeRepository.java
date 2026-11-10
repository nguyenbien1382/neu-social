package vn.neu.edu.social.auth.repository;

import vn.neu.edu.social.auth.entity.VerificationStatus;
import vn.neu.edu.social.auth.entity.VerificationType;
import vn.neu.edu.social.auth.entity.VerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {
    List<VerificationCode> findByAccountIdAndTypeAndStatus(
            Long accountId, VerificationType type, VerificationStatus status);

    Optional<VerificationCode> findFirstByAccountIdAndTypeAndStatusOrderByCreatedAtDesc(
            Long accountId, VerificationType type, VerificationStatus status);
}

