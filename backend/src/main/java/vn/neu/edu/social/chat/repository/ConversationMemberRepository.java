package vn.neu.edu.social.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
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
}
