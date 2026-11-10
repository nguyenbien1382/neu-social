package vn.neu.edu.social.social.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.neu.edu.social.auth.entity.Account;

import java.time.LocalDateTime;
@Entity
@Table(name = "blocks")
@Getter @Setter @NoArgsConstructor
public class Block {
    @EmbeddedId
    private BlockId id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Block(BlockId id) { this.id = id; }
}
