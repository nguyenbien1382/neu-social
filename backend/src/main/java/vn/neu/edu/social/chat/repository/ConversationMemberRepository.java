package vn.neu.edu.social.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationMemberId;

import java.util.Collection;
import java.util.List;

public interface ConversationMemberRepository
        extends JpaRepository<ConversationMember, ConversationMemberId> {

    List<ConversationMember> findByIdConversationIdIn(Collection<Long> conversationIds);

    List<ConversationMember> findByIdConversationIdOrderByJoinedAtAsc(Long conversationId);

    long countByIdConversationId(Long conversationId);

    @Query("select m.id.accountId from ConversationMember m where m.id.conversationId = :id")
    List<Long> findAccountIds(@Param("id") Long conversationId);

    /** Two people became friends: a message request between them is accepted automatically. */
    @Modifying(clearAutomatically = true)
    @Query(value = """
           UPDATE conversation_members SET request_pending = FALSE
           WHERE request_pending AND conversation_id IN (SELECT id FROM conversations WHERE direct_key = :directKey)
           """, nativeQuery = true)
    int clearRequests(@Param("directKey") String directKey);
}
