package vn.neu.edu.social.social.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.neu.edu.social.auth.entity.Account;

import java.time.LocalDateTime;
@Entity
@Table(name = "follows")
@Getter @Setter @NoArgsConstructor
public class Follow {
    @EmbeddedId
    private FollowId id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Follow(FollowId id) { this.id = id; }
}
