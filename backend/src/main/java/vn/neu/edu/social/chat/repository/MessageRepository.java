package vn.neu.edu.social.chat.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.entity.Message;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /*
     * Group chats only show a member what was sent after they joined (direct chats show everything).
     * Callers pass that start as :since (ChatAccess.historyStart); the queries below that work across
     * several conversations check it themselves, with :group = ConversationType.GROUP.
     */

    /**
     * History for one viewer, newest first, older than :before, sent at or after :since and after :afterId,
     * without what they deleted "for me".
     */
    @Query("""
           select m from Message m
           where m.conversationId = :conversationId and m.id < :before and m.id > :afterId and m.createdAt >= :since
             and not exists (select 1 from MessageHidden h
                             where h.id.messageId = m.id and h.id.accountId = :me)
           order by m.id desc
           """)
    List<Message> findHistory(@Param("conversationId") Long conversationId, @Param("me") Long me,
                              @Param("before") Long before, @Param("afterId") long afterId,
                              @Param("since") LocalDateTime since, Pageable limit);

    /** Visible pinned messages of a conversation (excludes recalled, admin-hidden, deleted-for-me, cleared, and pre-join). */
    @Query("""
           select m from Message m
           where m.conversationId = :conversationId and m.pinnedAt is not null
             and m.recalledAt is null and m.hiddenAt is null
             and m.id > :afterId and m.createdAt >= :since
             and not exists (select 1 from MessageHidden h
                             where h.id.messageId = m.id and h.id.accountId = :me)
           order by m.pinnedAt desc
           """)
    List<Message> findVisiblePinned(@Param("conversationId") Long conversationId,
                                    @Param("me") Long me,
                                    @Param("afterId") long afterId,
                                    @Param("since") LocalDateTime since);

    Optional<Message> findFirstByConversationIdOrderByIdDesc(Long conversationId);

    /** The newest message of each conversation that this viewer may see and has not deleted "for me". */
    @Query("""
           select m from Message m
           where m.id in (select max(x.id) from Message x, ConversationMember cm, Conversation cv
                          where x.conversationId in :ids
                            and cm.id.conversationId = x.conversationId and cm.id.accountId = :me
                            and cv.id = x.conversationId
                            and (cv.type <> :group or x.createdAt >= cm.joinedAt)
                            and (cm.clearedMessageId is null or x.id > cm.clearedMessageId)
                            and not exists (select 1 from MessageHidden h
                                            where h.id.messageId = x.id and h.id.accountId = :me)
                          group by x.conversationId)
           """)
    List<Message> findLatest(@Param("ids") Collection<Long> ids, @Param("me") Long me,
                             @Param("group") ConversationType group);

    /** Rows of [conversationId, unread count] for one member (excludes recalled, hidden, deleted-for-me, cleared & pre-join). */
    @Query("""
           select m.conversationId, count(m) from Message m, ConversationMember cm, Conversation cv
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and cv.id = m.conversationId
             and m.conversationId in :ids and m.senderId <> :me
             and m.recalledAt is null and m.hiddenAt is null
             and (cv.type <> :group or m.createdAt >= cm.joinedAt)
             and (cm.clearedMessageId is null or m.id > cm.clearedMessageId)
             and ((cm.lastReadMessageId is not null and m.id > cm.lastReadMessageId)
                  or (cm.lastReadMessageId is null and (cm.lastReadAt is null or m.createdAt > cm.lastReadAt)))
             and not exists (select 1 from MessageHidden h
                             where h.id.messageId = m.id and h.id.accountId = :me)
           group by m.conversationId
           """)
    List<Object[]> countUnread(@Param("me") Long me, @Param("ids") Collection<Long> ids,
                               @Param("group") ConversationType group);

    /** Badge on the messages icon: conversations with unread live messages, muted/requests/blocked-direct excluded. */
    @Query("""
           select count(distinct m.conversationId) from Message m, ConversationMember cm, Conversation cv
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and cv.id = m.conversationId
             and cm.muted = false and cm.requestPending = false and m.senderId <> :me
             and m.recalledAt is null and m.hiddenAt is null
             and (cv.type <> :group or m.createdAt >= cm.joinedAt)
             and (cm.clearedMessageId is null or m.id > cm.clearedMessageId)
             and (cv.type = :group or not exists (
                   select 1 from ConversationMember other, Block b
                   where other.id.conversationId = cv.id and other.id.accountId <> :me
                     and ((b.id.blockerId = :me and b.id.blockedId = other.id.accountId)
                       or (b.id.blockerId = other.id.accountId and b.id.blockedId = :me))))
             and (cv.type = :group or not exists (
                   select 1 from ConversationMember other, ChatBlock cb
                   where other.id.conversationId = cv.id and other.id.accountId <> :me
                     and ((cb.id.blockerId = :me and cb.id.blockedId = other.id.accountId)
                       or (cb.id.blockerId = other.id.accountId and cb.id.blockedId = :me))))
             and ((cm.lastReadMessageId is not null and m.id > cm.lastReadMessageId)
                  or (cm.lastReadMessageId is null and (cm.lastReadAt is null or m.createdAt > cm.lastReadAt)))
             and not exists (select 1 from MessageHidden h
                             where h.id.messageId = m.id and h.id.accountId = :me)
           """)
    long countUnreadConversations(@Param("me") Long me, @Param("group") ConversationType group);

    /** Message requests waiting for me that have at least one live message (excluding blocked peers). */
    @Query("""
           select count(distinct m.conversationId) from Message m, ConversationMember cm
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and cm.requestPending = true
             and m.recalledAt is null and m.hiddenAt is null
             and (cm.clearedMessageId is null or m.id > cm.clearedMessageId)
             and not exists (
                   select 1 from ConversationMember other, Block b
                   where other.id.conversationId = cm.id.conversationId and other.id.accountId <> :me
                     and ((b.id.blockerId = :me and b.id.blockedId = other.id.accountId)
                       or (b.id.blockerId = other.id.accountId and b.id.blockedId = :me)))
             and not exists (
                   select 1 from ConversationMember other, ChatBlock cb
                   where other.id.conversationId = cm.id.conversationId and other.id.accountId <> :me
                     and ((cb.id.blockerId = :me and cb.id.blockedId = other.id.accountId)
                       or (cb.id.blockerId = other.id.accountId and cb.id.blockedId = :me)))
           """)
    long countRequests(@Param("me") Long me);

    /**
     * Text messages of one conversation containing :pattern (accent- and case-insensitive), that the
     * viewer may see: sent at or after :since and after :afterId, not recalled or hidden, not deleted "for me". Newest first.
     */
    @Query(value = """
           SELECT m.* FROM messages m
           WHERE m.conversation_id = :conversationId AND m.id < :before AND m.id > :afterId AND m.created_at >= :since
             AND m.message_type = 'TEXT' AND m.recalled_at IS NULL AND m.hidden_at IS NULL
             AND norm_text(m.content) LIKE norm_text(:pattern) ESCAPE '!'
             AND NOT EXISTS (SELECT 1 FROM message_hidden h WHERE h.message_id = m.id AND h.account_id = :me)
           ORDER BY m.id DESC
           LIMIT :limit
           """, nativeQuery = true)
    List<Message> search(@Param("conversationId") Long conversationId, @Param("me") Long me,
                         @Param("pattern") String pattern, @Param("before") Long before,
                         @Param("afterId") long afterId, @Param("since") LocalDateTime since,
                         @Param("limit") int limit);

    /**
     * Was this file sent (and not recalled, hidden by admin, cleared, or deleted "for me") in a conversation the
     * account belongs to, in a message they may see? (document downloads)
     */
    @Query("""
           select count(m) > 0 from Message m, ConversationMember cm, Conversation cv
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and cv.id = m.conversationId
             and (cv.type <> :group or m.createdAt >= cm.joinedAt)
             and (cm.clearedMessageId is null or m.id > cm.clearedMessageId)
             and m.file.id = :fileId and m.recalledAt is null and m.hiddenAt is null
             and not exists (select 1 from MessageHidden h
                             where h.id.messageId = m.id and h.id.accountId = :me)
           """)
    boolean isFileSharedWith(@Param("fileId") Long fileId, @Param("me") Long me,
                             @Param("group") ConversationType group);
}
