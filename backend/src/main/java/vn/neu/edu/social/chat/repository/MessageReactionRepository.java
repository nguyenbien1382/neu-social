package vn.neu.edu.social.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.MessageReaction;
import vn.neu.edu.social.chat.entity.MessageReactionId;

import java.util.Collection;
import java.util.List;

public interface MessageReactionRepository extends JpaRepository<MessageReaction, MessageReactionId> {

    List<MessageReaction> findByIdMessageIdIn(Collection<Long> messageIds);

    @Modifying
    @Query("delete from MessageReaction r where r.id = :id")
    int deleteIfExists(@Param("id") MessageReactionId id);

    @Modifying
    @Query("delete from MessageReaction r where r.id.messageId = :messageId")
    int deleteAllOfMessage(@Param("messageId") Long messageId);
}
