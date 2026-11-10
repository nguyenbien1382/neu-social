package vn.neu.edu.social.chat.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.Message;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** History for one viewer, newest first, older than :before, without what they deleted "for me". */
    @Query("""
           select m from Message m
           where m.conversationId = :conversationId and m.id < :before
             and not exists (select 1 from MessageHidden h
                             where h.id.messageId = m.id and h.id.accountId = :me)
           order by m.id desc
           """)
    List<Message> findHistory(@Param("conversationId") Long conversationId, @Param("me") Long me,
                              @Param("before") Long before, Pageable limit);

    /** Pinned messages of a conversation, most recently pinned first. */
    List<Message> findByConversationIdAndPinnedAtIsNotNullOrderByPinnedAtDesc(Long conversationId);

    Optional<Message> findFirstByConversationIdOrderByIdDesc(Long conversationId);

    /** The newest message of each conversation that this viewer has not deleted "for me". */
    @Query("""
           select m from Message m
           where m.id in (select max(x.id) from Message x
                          where x.conversationId in :ids
                            and not exists (select 1 from MessageHidden h
                                            where h.id.messageId = x.id and h.id.accountId = :me)
                          group by x.conversationId)
           """)
    List<Message> findLatest(@Param("ids") Collection<Long> ids, @Param("me") Long me);

    /** Rows of [conversationId, unread count] for one member. */
    @Query("""
           select m.conversationId, count(m) from Message m, ConversationMember cm
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and m.conversationId in :ids and m.senderId <> :me
             and (cm.lastReadAt is null or m.createdAt > cm.lastReadAt)
           group by m.conversationId
           """)
    List<Object[]> countUnread(@Param("me") Long me, @Param("ids") Collection<Long> ids);

    /** Badge on the messages icon: conversations with unread messages, muted ones excluded. */
    @Query("""
           select count(distinct m.conversationId) from Message m, ConversationMember cm
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and cm.muted = false and m.senderId <> :me
             and (cm.lastReadAt is null or m.createdAt > cm.lastReadAt)
           """)
    long countUnreadConversations(@Param("me") Long me);

    /** Was this file sent (and not recalled) in a conversation the account belongs to? (document downloads) */
    @Query("""
           select count(m) > 0 from Message m, ConversationMember cm
           where cm.id.conversationId = m.conversationId and cm.id.accountId = :me
             and m.file.id = :fileId and m.recalledAt is null
           """)
    boolean isFileSharedWith(@Param("fileId") Long fileId, @Param("me") Long me);
}
