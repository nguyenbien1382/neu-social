package vn.neu.edu.social.auth.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByEmail(String email);
    boolean existsByEmail(String email);

    /** Just the status, for the per-request check in JwtAuthFilter / StompAuthInterceptor. */
    @Query("select a.status from Account a where a.id = :id")
    Optional<AccountStatus> findStatusById(@Param("id") Long id);
}
