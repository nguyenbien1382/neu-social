package vn.neu.edu.social.interaction.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "comments")
@Getter @Setter @NoArgsConstructor
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(name = "parent_id")
    private Long parentId;                // null = level 1; otherwise the id of a level-1 or level-2 comment (max depth is 3)

    @Column(name = "is_anonymous", nullable = false)
    private boolean anonymous = false;    // only on comments of group posts; fixed at creation

    @Column(columnDefinition = "TEXT")
    private String content;               // null for an image-only comment

    @Column(name = "image_file_id")
    private Long imageFileId;             // optional picture, an IMAGE file uploaded by the author

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CommentStatus status = CommentStatus.VISIBLE;

    @Column(name = "cascade_hidden", nullable = false)
    private boolean cascadeHidden = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;      // set only when the author edits
}
