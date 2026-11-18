package vn.neu.edu.social.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.notification.entity.NotificationActor;

import java.util.List;

public interface NotificationActorRepository extends JpaRepository<NotificationActor, NotificationActor.Id> {

    /** Actors of one grouped notification, oldest first. */
    @Query("""
           select a.id.actorId from NotificationActor a
           where a.id.notificationId = :id
           order by a.createdAt asc, a.id.actorId asc
           """)
    List<Long> findActorIds(@Param("id") Long notificationId);
}
