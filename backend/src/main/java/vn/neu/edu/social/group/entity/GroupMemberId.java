package vn.neu.edu.social.group.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Embeddable
@Getter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
public class GroupMemberId implements Serializable {
    @Column(name = "group_id")
    private Long groupId;
    @Column(name = "account_id")
    private Long accountId;
}
