package vn.neu.edu.social.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.notification.entity.NotificationActor;

import java.util.Collection;
import java.util.List;

public interface NotificationActorRepository extends JpaRepository<NotificationActor, NotificationActor.Id> {

    @Modifying
    @Query(value = "INSERT INTO notification_actors (notification_id, actor_id) VALUES (:notificationId, :actorId) ON CONFLICT (notification_id, actor_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("notificationId") Long notificationId, @Param("actorId") Long actorId);

    @Modifying
    @Query("delete from NotificationActor a where a.id.notificationId = :notificationId and a.id.actorId = :actorId")
    int deleteActor(@Param("notificationId") Long notificationId, @Param("actorId") Long actorId);

    /** Actors of one grouped notification, oldest first. */
    @Query("""
           select a.id.actorId from NotificationActor a
           where a.id.notificationId = :id
           order by a.createdAt asc, a.id.actorId asc
           """)
    List<Long> findActorIds(@Param("id") Long notificationId);

    /** Batch-loads actors for a page of grouped notifications, oldest first. */
    @Query("""
           select a from NotificationActor a
           where a.id.notificationId in :ids
           order by a.createdAt asc, a.id.actorId asc
           """)
    List<NotificationActor> findByNotificationIds(@Param("ids") Collection<Long> ids);
}
