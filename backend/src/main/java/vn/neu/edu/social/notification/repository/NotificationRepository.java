package vn.neu.edu.social.notification.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.notification.entity.Notification;
import vn.neu.edu.social.notification.entity.NotificationType;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    void deleteByRecipientIdAndActorIdAndType(Long recipientId, Long actorId, NotificationType type);

    void deleteByRecipientIdAndActorIdAndTypeAndTargetTypeAndTargetId(
            Long recipientId, Long actorId, NotificationType type, String targetType, Long targetId);

    List<Notification> findByRecipientIdOrderByIdDesc(Long recipientId, Pageable limit);

    List<Notification> findByRecipientIdAndIdLessThanOrderByIdDesc(Long recipientId, Long before, Pageable limit);

    long countByRecipientIdAndReadFalse(Long recipientId);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    @Modifying
    @Query("update Notification n set n.read = true where n.recipientId = :me and n.read = false")
    int markAllRead(@Param("me") Long me);
}
