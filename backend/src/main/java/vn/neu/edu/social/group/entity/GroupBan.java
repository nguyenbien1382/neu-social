package vn.neu.edu.social.group.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Someone the group's moderators keep out: they cannot join, ask to join or be invited. */
@Entity
@Table(name = "group_bans")
@Getter @NoArgsConstructor
public class GroupBan {

    @EmbeddedId
    private GroupMemberId id;            // same (group_id, account_id) pair as a membership

    @Column(name = "banned_by")
    private Long bannedBy;

    @Column(length = 500)
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public GroupBan(Long groupId, Long accountId, Long bannedBy, String reason) {
        this.id = new GroupMemberId(groupId, accountId);
        this.bannedBy = bannedBy;
        this.reason = reason;
    }
}
