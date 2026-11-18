package vn.neu.edu.social.notification.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.notification.entity.Notification;
import vn.neu.edu.social.notification.entity.NotificationType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    void deleteByRecipientIdAndActorIdAndType(Long recipientId, Long actorId, NotificationType type);

    void deleteByRecipientIdAndActorIdAndTypeAndTargetTypeAndTargetId(
            Long recipientId, Long actorId, NotificationType type, String targetType, Long targetId);

    /** The unread notification a new one of the same kind is grouped into. */
    Optional<Notification> findFirstByRecipientIdAndTypeAndTargetTypeAndTargetIdAndReadFalseAndActorIdIsNotNullOrderByIdDesc(
            Long recipientId, NotificationType type, String targetType, Long targetId);

    List<Notification> findByRecipientIdAndTypeAndTargetTypeAndTargetId(
            Long recipientId, NotificationType type, String targetType, Long targetId);

    List<Notification> findByRecipientIdOrderByIdDesc(Long recipientId, Pageable limit);

    List<Notification> findByRecipientIdAndIdLessThanOrderByIdDesc(Long recipientId, Long before, Pageable limit);

    long countByRecipientIdAndReadFalse(Long recipientId);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    /** Deletes the notifications of the given types that point at any of these targets. */
    @Modifying
    @Query("""
           delete from Notification n
           where n.targetType = :targetType and n.targetId in :targetIds and n.type in :types
           """)
    int deleteByTargets(@Param("targetType") String targetType, @Param("targetIds") Collection<Long> targetIds,
                        @Param("types") Collection<NotificationType> types);

    /** Keeps the notifications of the given types but removes their link to any of these targets. */
    @Modifying
    @Query("""
           update Notification n set n.targetType = null, n.targetId = null
           where n.targetType = :targetType and n.targetId in :targetIds and n.type in :types
           """)
    int unlinkTargets(@Param("targetType") String targetType, @Param("targetIds") Collection<Long> targetIds,
                      @Param("types") Collection<NotificationType> types);

    @Modifying
    @Query("update Notification n set n.read = true where n.recipientId = :me and n.read = false")
    int markAllRead(@Param("me") Long me);
}
