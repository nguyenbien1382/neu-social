package vn.neu.edu.social.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.io.Serializable;
import java.time.LocalDateTime;

/** One of the people behind a grouped notification ("A và 4 người khác..."). */
@Entity
@Table(name = "notification_actors")
@Getter @NoArgsConstructor
public class NotificationActor {

    @EmbeddedId
    private Id id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public NotificationActor(Long notificationId, Long actorId) {
        this.id = new Id(notificationId, actorId);
    }

    @Embeddable
    @Getter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class Id implements Serializable {
        @Column(name = "notification_id")
        private Long notificationId;
        @Column(name = "actor_id")
        private Long actorId;
    }
}
