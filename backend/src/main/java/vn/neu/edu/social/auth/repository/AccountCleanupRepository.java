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
    @Query(value = "DELETE FROM chat_blocks WHERE blocker_id = :id OR blocked_id = :id", nativeQuery = true)
    int deleteChatBlocks(@Param("id") Long id);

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

    @Modifying
    @Query(value = "DELETE FROM message_reactions WHERE account_id = :id", nativeQuery = true)
    int deleteMessageReactions(@Param("id") Long id);

    // ---------- own content ----------

    @Query(value = "SELECT id FROM posts WHERE author_id = :id AND status <> 'DELETED'", nativeQuery = true)
    List<Long> findLivePostIds(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE posts SET status = 'DELETED', pinned_at = NULL WHERE author_id = :id AND status <> 'DELETED'",
           nativeQuery = true)
    int deletePosts(@Param("id") Long id);

    @Query(value = "SELECT id FROM comments WHERE author_id = :id AND status <> 'DELETED'", nativeQuery = true)
    List<Long> findLiveCommentIds(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE comments SET status = 'DELETED' WHERE author_id = :id AND status <> 'DELETED'",
           nativeQuery = true)
    int deleteComments(@Param("id") Long id);

    @Query(value = """
           SELECT c.id FROM comments c
           JOIN comments parent ON c.parent_id = parent.id
           WHERE parent.status = 'DELETED' AND c.status = 'VISIBLE'
           """, nativeQuery = true)
    List<Long> findVisibleRepliesOfDeletedComments();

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

    @Modifying
    @Query(value = """
           UPDATE posts p SET accepted_comment_id = NULL
           FROM comments c
           WHERE p.accepted_comment_id = c.id AND c.status = 'DELETED'
           """, nativeQuery = true)
    int clearDeletedAcceptedAnswers();

    // ---------- groups ----------

    @Modifying
    @Query(value = "DELETE FROM group_members WHERE account_id = :id", nativeQuery = true)
    int deleteGroupMemberships(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM group_invites WHERE invitee_id = :id OR inviter_id = :id", nativeQuery = true)
    int deleteGroupInvites(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM group_bans WHERE account_id = :id", nativeQuery = true)
    int deleteGroupBans(@Param("id") Long id);

    // ---------- notifications, search, settings ----------

    @Modifying
    @Query(value = "DELETE FROM notifications WHERE recipient_id = :id", nativeQuery = true)
    int deleteReceivedNotifications(@Param("id") Long id);

    @Modifying
    @Query(value = "DELETE FROM notification_actors WHERE actor_id = :id", nativeQuery = true)
    int deleteNotificationActors(@Param("id") Long id);

    /** For grouped notifications whose latest actor was deleted, promote the newest remaining actor. */
    @Modifying
    @Query(value = """
           UPDATE notifications n
           SET actor_id = sub.latest_actor,
               actor_count = sub.cnt,
               target_id = CASE WHEN n.type = 'FOLLOW' THEN sub.latest_actor ELSE n.target_id END
           FROM (
               SELECT na.notification_id,
                      COUNT(*)::int AS cnt,
                      (ARRAY_AGG(na.actor_id ORDER BY na.created_at DESC, na.actor_id DESC))[1] AS latest_actor
               FROM notification_actors na
               GROUP BY na.notification_id
           ) sub
           WHERE n.id = sub.notification_id
             AND (n.actor_id = :id OR n.actor_count <> sub.cnt
                  OR (n.type = 'FOLLOW' AND n.target_id = :id))
           """, nativeQuery = true)
    int reconcileGroupedNotifications(@Param("id") Long id);

    /** Delete notifications whose sole actor was :id (no remaining actors in notification_actors). */
    @Modifying
    @Query(value = """
           DELETE FROM notifications n
           WHERE n.actor_id = :id
             AND NOT EXISTS (SELECT 1 FROM notification_actors na WHERE na.notification_id = n.id)
           """, nativeQuery = true)
    int deleteOrphanedActorNotifications(@Param("id") Long id);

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
