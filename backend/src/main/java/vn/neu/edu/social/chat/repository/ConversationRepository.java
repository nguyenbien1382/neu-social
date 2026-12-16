package vn.neu.edu.social.chat.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.Conversation;
import vn.neu.edu.social.chat.entity.ConversationType;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('direct_chat:' || :key))", nativeQuery = true)
    void lockDirectKey(@Param("key") String directKey);

    /** Lightweight projection so Conversation is not cached in L1 before an optional FOR UPDATE lock. */
    interface ConversationHeader {
        ConversationType getType();
        LocalDateTime getLastMessageAt();
    }

    @Query("select c.type as type, c.lastMessageAt as lastMessageAt from Conversation c where c.id = :id")
    Optional<ConversationHeader> findHeaderById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conversation c where c.id = :id")
    Optional<Conversation> findByIdForUpdate(@Param("id") Long id);

    Optional<Conversation> findByDirectKey(String directKey);

    /**
     * My conversations, newest activity first. Direct chats with no visible message after the member's
     * clear boundary (or with no message yet) are hidden.
     * requests = false: my inbox; true: message requests I have not accepted yet ("Tin nhắn chờ").
     */
    @Query(value = """
           select c from Conversation c
           where exists (select 1 from ConversationMember m
                         where m.id.conversationId = c.id and m.id.accountId = :me
                           and m.requestPending = :requests
                           and (c.type = :group
                                or (c.lastMessageAt is not null
                                    and (m.clearedMessageId is null
                                         or exists (select 1 from Message msg
                                                    where msg.conversationId = c.id
                                                      and msg.id > m.clearedMessageId)))))
           order by coalesce(c.lastMessageAt, c.createdAt) desc, c.id desc
           """,
           countQuery = """
           select count(c) from Conversation c
           where exists (select 1 from ConversationMember m
                         where m.id.conversationId = c.id and m.id.accountId = :me
                           and m.requestPending = :requests
                           and (c.type = :group
                                or (c.lastMessageAt is not null
                                    and (m.clearedMessageId is null
                                         or exists (select 1 from Message msg
                                                    where msg.conversationId = c.id
                                                      and msg.id > m.clearedMessageId)))))
           """)
    Page<Conversation> findMine(@Param("me") Long me, @Param("group") ConversationType group,
                                @Param("requests") boolean requests, Pageable limit);
}
