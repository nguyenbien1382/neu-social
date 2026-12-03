package vn.neu.edu.social.profile.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.neu.edu.social.auth.entity.AccountRole;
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

    @Query("""
       select p from Profile p join fetch p.account a
       where p.accountId in :ids
       """)
    List<Profile> findAllWithAccountByIds(@Param("ids") Collection<Long> ids);

    @Query(value = """
           select p from Profile p join fetch p.account a
           where a.role = :role and a.status in :statuses
             and (lower(p.fullName) like :pattern escape '\\' or lower(a.email) like :pattern escape '\\'
                  or lower(p.studentCode) like :pattern escape '\\')
           order by p.accountId desc
           """,
           countQuery = """
           select count(p) from Profile p join p.account a
           where a.role = :role and a.status in :statuses
             and (lower(p.fullName) like :pattern escape '\\' or lower(a.email) like :pattern escape '\\'
                  or lower(p.studentCode) like :pattern escape '\\')
           """)
    Page<Profile> searchForAdmin(@Param("role") AccountRole role,
                                 @Param("statuses") Collection<AccountStatus> statuses,
                                 @Param("pattern") String pattern, Pageable pageable);
}
