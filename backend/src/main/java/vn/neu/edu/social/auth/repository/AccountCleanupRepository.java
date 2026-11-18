package vn.neu.edu.social.auth.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.Account;

import java.util.List;

/**
 * The bulk deletes behind "Xóa tài khoản" (AccountDeletionService). Native SQL because they span tables
 * owned by several modules; every statement only touches rows that belong to :id.
 */
public interface AccountCleanupRepository extends Repository<Account, Long> {

    // ---------- relationships ----------

    @Modifying
    @Query(value = "DELETE FROM friendships WHERE sender_id = :id OR receiver_id = :id", nativeQuery = true)
    int deleteFriendships(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM follows WHERE follower_id = :id OR following_id = :id", nativeQuery = true)
    int deleteFollows(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM blocks WHERE blocker_id = :id OR blocked_id = :id", nativeQuery = true)
    int deleteBlocks(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM course_follows WHERE account_id = :id", nativeQuery = true)
    int deleteCourseFollows(@Param("id") Long id);

    // ---------- interactions ----------

    @Modifying
    @Query(value = "DELETE FROM post_likes WHERE account_id = :id", nativeQuery = true)
    int deletePostLikes(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM comment_likes WHERE account_id = :id", nativeQuery = true)
    int deleteCommentLikes(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM saved_posts WHERE account_id = :id", nativeQuery = true)
    int deleteSavedPosts(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM poll_votes WHERE account_id = :id", nativeQuery = true)
    int deletePollVotes(@Param("id") Long id);

    // ---------- own content ----------

    @Query(value = "SELECT id FROM posts WHERE author_id = :id AND status <> 'DELETED'", nativeQuery = true)
    List<Long> findLivePostIds(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE posts SET status = 'DELETED', pinned_at = NULL WHERE author_id = :id AND status <> 'DELETED'",
           nativeQuery = true)
    int deletePosts(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE comments SET status = 'DELETED' WHERE author_id = :id AND status <> 'DELETED'",
           nativeQuery = true)
    int deleteComments(@Param("id") Long id);

    /**
     * Replies under a deleted comment go with it, as in CommentService.delete. Run twice: comments are
     * at most three levels deep.
     */
    @Modifying
    @Query(value = """
           UPDATE comments c SET status = 'DELETED'
           FROM comments parent
           WHERE c.parent_id = parent.id AND parent.status = 'DELETED' AND c.status = 'VISIBLE'
           """, nativeQuery = true)
    int deleteRepliesOfDeletedComments();

    // ---------- groups ----------

    @Modifying
    @Query(value = "DELETE FROM group_members WHERE account_id = :id", nativeQuery = true)
    int deleteGroupMemberships(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM group_invites WHERE invitee_id = :id OR inviter_id = :id", nativeQuery = true)
    int deleteGroupInvites(@Param("id") Long id);

    // ---------- notifications, search, settings ----------

    @Modifying
    @Query(value = "DELETE FROM notifications WHERE recipient_id = :id OR actor_id = :id", nativeQuery = true)
    int deleteNotifications(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM notification_actors WHERE actor_id = :id", nativeQuery = true)
    int deleteNotificationActors(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM notification_preferences WHERE account_id = :id", nativeQuery = true)
    int deleteNotificationPreferences(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM search_histories WHERE account_id = :id", nativeQuery = true)
    int deleteSearchHistory(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM verification_codes WHERE account_id = :id", nativeQuery = true)
    int deleteVerificationCodes(@Param("id") Long id);

    // ---------- chats ----------

    @Query(value = """
           SELECT m.conversation_id FROM conversation_members m
           JOIN conversations c ON c.id = m.conversation_id
           WHERE m.account_id = :id AND c.type = 'GROUP'
           """, nativeQuery = true)
    List<Long> findGroupChatIds(@Param("id") Long id);
}
