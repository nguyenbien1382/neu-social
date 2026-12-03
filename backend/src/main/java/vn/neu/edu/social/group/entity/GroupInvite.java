package vn.neu.edu.social.group.entity;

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
import org.hibernate.annotations.CreationTimestamp;

import java.io.Serializable;
import java.time.LocalDateTime;

/** A member invited a friend to the group. One pending invitation per person and group. */
@Entity
@Table(name = "group_invites")
@Getter @NoArgsConstructor
public class GroupInvite {

    @EmbeddedId
    private Id id;

    @Setter
    @Column(name = "inviter_id", nullable = false)
    private Long inviterId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public GroupInvite(Long groupId, Long inviteeId, Long inviterId) {
        this.id = new Id(groupId, inviteeId);
        this.inviterId = inviterId;
    }

    @Embeddable
    @Getter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class Id implements Serializable {
        @Column(name = "group_id")
        private Long groupId;
        @Column(name = "invitee_id")
        private Long inviteeId;
    }
}
