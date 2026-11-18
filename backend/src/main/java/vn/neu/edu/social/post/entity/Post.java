package vn.neu.edu.social.post.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.profile.entity.Course;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "posts")
@Getter @Setter @NoArgsConstructor
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @Column(name = "group_id")
    private Long groupId;                 // used from Phase 6

    @Column(name = "original_post_id")
    private Long originalPostId;          // used from Phase 5 (SHARE)

    @Enumerated(EnumType.STRING)
    @Column(name = "post_type", nullable = false, length = 20)
    private PostType postType = PostType.NORMAL;

    @Column(name = "is_anonymous", nullable = false)
    private boolean anonymous = false;    // group posts only; fixed at creation, never exposed in responses

    @Column(columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostVisibility visibility = PostVisibility.PUBLIC;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostStatus status = PostStatus.VISIBLE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;      // set only when the author edits (decision 11)

    @Column(name = "accepted_comment_id")
    private Long acceptedCommentId;       // QUESTION only: the answer the author chose

    @Column(name = "pinned_at")
    private LocalDateTime pinnedAt;       // group posts only: pinned as an announcement

    @ManyToMany
    @JoinTable(name = "post_attachments",
            joinColumns = @JoinColumn(name = "post_id"),
            inverseJoinColumns = @JoinColumn(name = "file_id"))
    @OrderBy("id ASC")
    private Set<StoredFile> attachments = new LinkedHashSet<>();

    @ManyToMany
    @JoinTable(name = "post_tags",
            joinColumns = @JoinColumn(name = "post_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id"))
    private Set<Tag> tags = new LinkedHashSet<>();
}