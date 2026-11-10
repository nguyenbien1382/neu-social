package vn.neu.edu.social.group.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "group_members")
@Getter @Setter @NoArgsConstructor
public class GroupMember {

    @EmbeddedId
    private GroupMemberId id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupRole role = GroupRole.MEMBER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberStatus status = MemberStatus.JOINED;

    // Set by hand, not @CreationTimestamp (Bảng 11: "thời gian gửi yêu cầu hoặc tham gia"):
    // the request time at first, then updated to the approval time when the request is accepted.
    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    public GroupMember(GroupMemberId id, GroupRole role, MemberStatus status) {
        this.id = id;
        this.role = role;
        this.status = status;
        this.joinedAt = LocalDateTime.now();
    }
}
