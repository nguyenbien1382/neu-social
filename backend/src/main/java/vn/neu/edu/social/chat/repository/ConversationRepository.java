package vn.neu.edu.social.chat.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.Conversation;
import vn.neu.edu.social.chat.entity.ConversationType;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByDirectKey(String directKey);

    /**
     * My conversations, newest activity first. Direct chats with no message yet are hidden.
     * requests = false: my inbox; true: message requests I have not accepted yet ("Tin nhắn chờ").
     */
    @Query(value = """
           select c from Conversation c
           where exists (select 1 from ConversationMember m
                         where m.id.conversationId = c.id and m.id.accountId = :me
                           and m.requestPending = :requests)
             and (c.type = :group or c.lastMessageAt is not null)
           order by coalesce(c.lastMessageAt, c.createdAt) desc, c.id desc
           """,
           countQuery = """
           select count(c) from Conversation c
           where exists (select 1 from ConversationMember m
                         where m.id.conversationId = c.id and m.id.accountId = :me
                           and m.requestPending = :requests)
             and (c.type = :group or c.lastMessageAt is not null)
           """)
    Page<Conversation> findMine(@Param("me") Long me, @Param("group") ConversationType group,
                                @Param("requests") boolean requests, Pageable limit);
}
