package vn.neu.edu.social.notification.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Getter @Setter @NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    @Column(name = "actor_id")
    private Long actorId;                // null for system notifications (Phase 9)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Column(name = "target_type", length = 30)
    private String targetType;           // USER, POST, COMMENT, GROUP, CONVERSATION...

    @Column(name = "target_id")
    private Long targetId;

    @Column(nullable = false, length = 500)
    private String content;

    /** How many people this row stands for (grouped notifications); actorId is the latest of them. */
    @Column(name = "actor_count", nullable = false)
    private int actorCount = 1;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    // Mutable timestamp (not @CreationTimestamp, which Hibernate treats as immutable):
    // grouped unread notifications bump created_at when new actors arrive.
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void initCreatedAt() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
