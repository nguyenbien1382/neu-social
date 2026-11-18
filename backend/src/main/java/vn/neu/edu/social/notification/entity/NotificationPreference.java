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
import lombok.Setter;

import java.io.Serializable;

/** "Receive notifications of this type?" A missing row means yes. */
@Entity
@Table(name = "notification_preferences")
@Getter @Setter @NoArgsConstructor
public class NotificationPreference {

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private boolean enabled = true;

    public NotificationPreference(Long accountId, NotificationType type, boolean enabled) {
        this.id = new Id(accountId, type.name());
        this.enabled = enabled;
    }

    @Embeddable
    @Getter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class Id implements Serializable {
        @Column(name = "account_id")
        private Long accountId;
        @Column(name = "type", length = 30)
        private String type;
    }
}
