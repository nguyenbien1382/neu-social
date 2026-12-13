package vn.neu.edu.social.social.repository;

import vn.neu.edu.social.social.entity.Follow;
import vn.neu.edu.social.social.entity.FollowId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FollowRepository extends JpaRepository<Follow, FollowId> {

    @Modifying
    @Query(value = "INSERT INTO follows (follower_id, following_id) VALUES (:followerId, :followingId) ON CONFLICT (follower_id, following_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

    @Modifying
    @Query("delete from Follow f where f.id = :id")
    int deleteIfExists(@Param("id") FollowId id);

    @Query("""
           select count(f) from Follow f
           where f.id.followingId = :userId
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.id.followerId and b.id.blockedId = f.id.followingId)
                                or (b.id.blockerId = f.id.followingId and b.id.blockedId = f.id.followerId))
             and exists (select 1 from Account a where a.id = f.id.followerId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    long countByIdFollowingId(@Param("userId") Long userId);      // active followers of userId

    @Query("""
           select count(f) from Follow f
           where f.id.followerId = :userId
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.id.followerId and b.id.blockedId = f.id.followingId)
                                or (b.id.blockerId = f.id.followingId and b.id.blockedId = f.id.followerId))
             and exists (select 1 from Account a where a.id = f.id.followingId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    long countByIdFollowerId(@Param("userId") Long userId);       // active people userId follows

    @Modifying
    @Query("""
           delete from Follow f
           where (f.id.followerId = :a and f.id.followingId = :b)
              or (f.id.followerId = :b and f.id.followingId = :a)
           """)
    void deleteBetween(@Param("a") Long a, @Param("b") Long b);

    /** Active people following :id (excluding blocked), newest first. */
    @Query(value = """
           select f from Follow f
           where f.id.followingId = :id
             and f.id.followerId not in :excluded
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.id.followerId and b.id.blockedId = f.id.followingId)
                                or (b.id.blockerId = f.id.followingId and b.id.blockedId = f.id.followerId))
             and exists (select 1 from Account a where a.id = f.id.followerId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           order by f.createdAt desc, f.id.followerId desc
           """,
           countQuery = """
           select count(f) from Follow f
           where f.id.followingId = :id
             and f.id.followerId not in :excluded
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.id.followerId and b.id.blockedId = f.id.followingId)
                                or (b.id.blockerId = f.id.followingId and b.id.blockedId = f.id.followerId))
             and exists (select 1 from Account a where a.id = f.id.followerId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    org.springframework.data.domain.Page<Follow> findFollowers(@Param("id") Long id,
                                                               @Param("excluded") Collection<Long> excluded,
                                                               org.springframework.data.domain.Pageable pageable);

    /** Active people :id follows (excluding blocked), newest first. */
    @Query(value = """
           select f from Follow f
           where f.id.followerId = :id
             and f.id.followingId not in :excluded
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.id.followerId and b.id.blockedId = f.id.followingId)
                                or (b.id.blockerId = f.id.followingId and b.id.blockedId = f.id.followerId))
             and exists (select 1 from Account a where a.id = f.id.followingId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           order by f.createdAt desc, f.id.followingId desc
           """,
           countQuery = """
           select count(f) from Follow f
           where f.id.followerId = :id
             and f.id.followingId not in :excluded
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.id.followerId and b.id.blockedId = f.id.followingId)
                                or (b.id.blockerId = f.id.followingId and b.id.blockedId = f.id.followerId))
             and exists (select 1 from Account a where a.id = f.id.followingId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    org.springframework.data.domain.Page<Follow> findFollowing(@Param("id") Long id,
                                                               @Param("excluded") Collection<Long> excluded,
                                                               org.springframework.data.domain.Pageable pageable);

    // For the Phase 4 feed
    @Query("select f.id.followingId from Follow f where f.id.followerId = :id")
    List<Long> findFollowingIds(@Param("id") Long id);
}