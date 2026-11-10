package vn.neu.edu.social.profile.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.profile.entity.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
    boolean existsByStudentCode(String studentCode);
    @Query("""
       select p from Profile p
       join fetch p.account
       left join fetch p.major m
       left join fetch m.faculty
       where p.accountId = :id
       """)
    Optional<Profile> findDetailById(@Param("id") Long id);

    @Query("""
       select p from Profile p join p.account a
       where p.accountId in :ids and a.status = :status
       """)
    List<Profile> findByIdsAndStatus(@Param("ids") Collection<Long> ids,
                                     @Param("status") AccountStatus status);


}
