package vn.neu.edu.social.interaction.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "saved_posts")
@Getter @Setter @NoArgsConstructor
public class SavedPost {
    @EmbeddedId
    private SavedPostId id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public SavedPost(SavedPostId id) { this.id = id; }
}
