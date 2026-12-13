package vn.neu.edu.social.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.chat.entity.MessageHidden;
import vn.neu.edu.social.chat.entity.MessageHiddenId;

import java.util.Collection;
import java.util.List;

public interface MessageHiddenRepository extends JpaRepository<MessageHidden, MessageHiddenId> {

    @Modifying
    @Query(value = "INSERT INTO message_hidden (message_id, account_id) VALUES (:messageId, :accountId) ON CONFLICT (message_id, account_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("messageId") Long messageId, @Param("accountId") Long accountId);

    @Query("select h.id.messageId from MessageHidden h where h.id.accountId = :me and h.id.messageId in :ids")
    List<Long> findHiddenMessageIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);
}
