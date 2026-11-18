package vn.neu.edu.social.auth.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByEmail(String email);
    boolean existsByEmail(String email);

    /** Just the status, for the per-request check in JwtAuthFilter / StompAuthInterceptor. */
    @Query("select a.status from Account a where a.id = :id")
    Optional<AccountStatus> findStatusById(@Param("id") Long id);

    /** Lifts every temporary suspension that has ended. */
    @Modifying
    @Query("""
           update Account a set a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE, a.lockedUntil = null
           where a.status = vn.neu.edu.social.auth.entity.AccountStatus.LOCKED
             and a.lockedUntil is not null and a.lockedUntil <= :now
           """)
    int unlockExpired(@Param("now") LocalDateTime now);
}
