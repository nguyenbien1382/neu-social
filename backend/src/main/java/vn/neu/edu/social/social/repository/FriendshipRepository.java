package vn.neu.edu.social.social.repository;

import vn.neu.edu.social.social.entity.Friendship;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    @Query("""
           select f from Friendship f
           where (f.senderId = :a and f.receiverId = :b)
              or (f.senderId = :b and f.receiverId = :a)
           """)
    Optional<Friendship> findBetween(@Param("a") Long a, @Param("b") Long b);

    @Query("""
           select count(f) > 0 from Friendship f
           where f.status = :status
             and ((f.senderId = :a and f.receiverId = :b) or (f.senderId = :b and f.receiverId = :a))
           """)
    boolean existsBetweenWithStatus(@Param("a") Long a, @Param("b") Long b,
                                    @Param("status") FriendshipStatus status);

    Optional<Friendship> findBySenderIdAndReceiverIdAndStatus(Long senderId, Long receiverId,
                                                              FriendshipStatus status);

    Page<Friendship> findByReceiverIdAndStatusOrderByCreatedAtDesc(Long receiverId,
                                                                   FriendshipStatus status, Pageable pageable);

    Page<Friendship> findBySenderIdAndStatusOrderByCreatedAtDesc(Long senderId,
                                                                 FriendshipStatus status, Pageable pageable);

    @Query("""
           select f from Friendship f
           where f.status = :status and (f.senderId = :id or f.receiverId = :id)
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.senderId and b.id.blockedId = f.receiverId)
                                or (b.id.blockerId = f.receiverId and b.id.blockedId = f.senderId))
           order by f.acceptedAt desc
           """)
    Page<Friendship> findFriends(@Param("id") Long id, @Param("status") FriendshipStatus status,
                                 Pageable pageable);

    @Query("""
           select count(f) from Friendship f
           where f.status = :status and (f.senderId = :id or f.receiverId = :id)
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.senderId and b.id.blockedId = f.receiverId)
                                or (b.id.blockerId = f.receiverId and b.id.blockedId = f.senderId))
           """)
    long countFriends(@Param("id") Long id, @Param("status") FriendshipStatus status);

    /** Active people who are friends of both :a and :b (blocked pairs don't count), by id. */
    @Query(value = "SELECT fa.id FROM (" + "SELECT CASE WHEN f.sender_id = :a THEN f.receiver_id ELSE f.sender_id END AS id"
            + " FROM friendships f WHERE f.status = 'ACCEPTED' AND (f.sender_id = :a OR f.receiver_id = :a)"
            + " AND NOT EXISTS (SELECT 1 FROM blocks b WHERE (b.blocker_id = f.sender_id AND b.blocked_id = f.receiver_id)"
            + " OR (b.blocker_id = f.receiver_id AND b.blocked_id = f.sender_id))) fa"
            + " JOIN (SELECT CASE WHEN f.sender_id = :b THEN f.receiver_id ELSE f.sender_id END AS id"
            + " FROM friendships f WHERE f.status = 'ACCEPTED' AND (f.sender_id = :b OR f.receiver_id = :b)"
            + " AND NOT EXISTS (SELECT 1 FROM blocks b WHERE (b.blocker_id = f.sender_id AND b.blocked_id = f.receiver_id)"
            + " OR (b.blocker_id = f.receiver_id AND b.blocked_id = f.sender_id))) fb ON fb.id = fa.id"
            + " JOIN accounts acc ON acc.id = fa.id AND acc.status = 'ACTIVE'"
            + " ORDER BY fa.id",
           nativeQuery = true)
    List<Long> findMutualFriendIds(@Param("a") Long a, @Param("b") Long b);

    // For the Phase 4 feed
    @Query("""
           select case when f.senderId = :id then f.receiverId else f.senderId end
           from Friendship f
           where f.status = :status and (f.senderId = :id or f.receiverId = :id)
             and not exists (select 1 from Block b
                             where (b.id.blockerId = f.senderId and b.id.blockedId = f.receiverId)
                                or (b.id.blockerId = f.receiverId and b.id.blockedId = f.senderId))
           """)
    List<Long> findFriendIds(@Param("id") Long id, @Param("status") FriendshipStatus status);
}