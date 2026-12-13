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
    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('notif:' || :key))", nativeQuery = true)
    void lockGroupKey(@Param("key") String key);

    void deleteByRecipientIdAndActorIdAndType(Long recipientId, Long actorId, NotificationType type);

    @Modifying
    @Query("""
           delete from Notification n
           where n.recipientId = :recipientId and n.actorId = :actorId
             and n.type = :type and n.targetType = 'GROUP' and n.targetId = :groupId
             and n.content like 'muốn tham gia nhóm%'
           """)
    int deleteGroupJoinRequest(@Param("recipientId") Long recipientId, @Param("actorId") Long actorId,
                               @Param("type") NotificationType type, @Param("groupId") Long groupId);

    void deleteByRecipientIdAndActorIdAndTypeAndTargetTypeAndTargetId(
            Long recipientId, Long actorId, NotificationType type, String targetType, Long targetId);

    /** The unread notification a new one of the same kind is grouped into. */
    Optional<Notification> findFirstByRecipientIdAndTypeAndTargetTypeAndTargetIdAndReadFalseAndActorIdIsNotNullOrderByIdDesc(
            Long recipientId, NotificationType type, String targetType, Long targetId);

    /** For FOLLOW grouping: collapse all unread FOLLOW notifications for the recipient into one row. */
    Optional<Notification> findFirstByRecipientIdAndTypeAndReadFalseAndActorIdIsNotNullOrderByIdDesc(
            Long recipientId, NotificationType type);

    List<Notification> findByRecipientIdAndTypeAndTargetTypeAndTargetId(
            Long recipientId, NotificationType type, String targetType, Long targetId);

    List<Notification> findByRecipientIdAndType(Long recipientId, NotificationType type);

    @Modifying
    @Query("""
           delete from Notification n
           where n.recipientId = :recipientId and n.type = :type
             and n.targetType = :targetType and n.targetId = :targetId
           """)
    int deleteByRecipientAndTarget(@Param("recipientId") Long recipientId, @Param("type") NotificationType type,
                                   @Param("targetType") String targetType, @Param("targetId") Long targetId);

    @Query("""
           select n from Notification n
           where n.recipientId = :recipientId
             and (n.actorId is null or n.actorId not in :excluded)
           order by n.createdAt desc, n.id desc
           """)
    List<Notification> findVisibleFirstPage(@Param("recipientId") Long recipientId,
                                            @Param("excluded") Collection<Long> excluded,
                                            Pageable limit);

    @Query("""
           select n from Notification n
           where n.recipientId = :recipientId and n.id < :before
             and (n.actorId is null or n.actorId not in :excluded
                  or exists (select 1 from NotificationActor na
                             where na.id.notificationId = n.id and na.id.actorId not in :excluded))
           order by n.id desc
           """)
    List<Notification> findVisibleBefore(@Param("recipientId") Long recipientId,
                                         @Param("before") Long before,
                                         @Param("excluded") Collection<Long> excluded,
                                         Pageable limit);

    @Query("""
           select n from Notification n
           where n.recipientId = :recipientId
             and (n.actorId is null or n.actorId not in :excluded
                  or exists (select 1 from NotificationActor na
                             where na.id.notificationId = n.id and na.id.actorId not in :excluded))
           order by n.id desc
           """)
    List<Notification> findVisibleByIdDesc(@Param("recipientId") Long recipientId,
                                           @Param("excluded") Collection<Long> excluded,
                                           Pageable limit);

    @Query("""
           select count(n) from Notification n
           where n.recipientId = :recipientId and n.read = false
             and (n.actorId is null or n.actorId not in :excluded
                  or exists (select 1 from NotificationActor na
                             where na.id.notificationId = n.id and na.id.actorId not in :excluded))
           """)
    long countVisibleUnread(@Param("recipientId") Long recipientId,
                            @Param("excluded") Collection<Long> excluded);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    @Modifying
    @Query("update Notification n set n.read = true where n.id = :id and n.recipientId = :me and n.read = false")
    int markRead(@Param("id") Long id, @Param("me") Long me);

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
