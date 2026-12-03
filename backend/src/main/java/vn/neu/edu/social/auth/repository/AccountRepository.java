package vn.neu.edu.social.auth.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    interface AuthState {
        AccountStatus getStatus();
        AccountRole getRole();
        int getTokenVersion();
    }

    Optional<Account> findByEmail(String email);
    boolean existsByEmail(String email);

    /** Just the status, for callers that only need an active check. */
    @Query("select a.status from Account a where a.id = :id")
    Optional<AccountStatus> findStatusById(@Param("id") Long id);

    /** Live status, role, and token version for per-request JWT & STOMP checks. */
    @Query("select a.status as status, a.role as role, a.tokenVersion as tokenVersion from Account a where a.id = :id")
    Optional<AuthState> findAuthStateById(@Param("id") Long id);

    @Query("select a.id from Account a where a.id in :ids and a.status = :status")
    List<Long> findIdsByIdInAndStatus(@Param("ids") Collection<Long> ids, @Param("status") AccountStatus status);

    /** Lifts every temporary suspension that has ended. */
    @Modifying
    @Query("""
           update Account a set a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE, a.lockedUntil = null
           where a.status = vn.neu.edu.social.auth.entity.AccountStatus.LOCKED
             and a.lockedUntil is not null and a.lockedUntil <= :now
           """)
    int unlockExpired(@Param("now") LocalDateTime now);
}
