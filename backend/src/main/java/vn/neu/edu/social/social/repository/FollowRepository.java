package vn.neu.edu.social.social.repository;

import vn.neu.edu.social.social.entity.Follow;
import vn.neu.edu.social.social.entity.FollowId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FollowRepository extends JpaRepository<Follow, FollowId> {

    long countByIdFollowingId(Long userId);      // followers of userId
    long countByIdFollowerId(Long userId);       // people userId follows

    @Modifying
    @Query("""
           delete from Follow f
           where (f.id.followerId = :a and f.id.followingId = :b)
              or (f.id.followerId = :b and f.id.followingId = :a)
           """)
    void deleteBetween(@Param("a") Long a, @Param("b") Long b);

    /** People following :id, newest first. */
    org.springframework.data.domain.Page<Follow> findByIdFollowingIdOrderByCreatedAtDesc(
            Long id, org.springframework.data.domain.Pageable pageable);

    /** People :id follows, newest first. */
    org.springframework.data.domain.Page<Follow> findByIdFollowerIdOrderByCreatedAtDesc(
            Long id, org.springframework.data.domain.Pageable pageable);

    // For the Phase 4 feed
    @Query("select f.id.followingId from Follow f where f.id.followerId = :id")
    List<Long> findFollowingIds(@Param("id") Long id);
}