package vn.neu.edu.social.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** A poll attached to a post. Its options are fixed once the post is published. */
@Entity
@Table(name = "polls")
@Getter @Setter @NoArgsConstructor
public class Poll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false, unique = true)
    private Long postId;

    @Column(name = "multiple_choice", nullable = false)
    private boolean multipleChoice;

    @Column(name = "closes_at")
    private LocalDateTime closesAt;          // null = open until the author deletes the post

    public boolean isClosed() {
        return closesAt != null && !closesAt.isAfter(LocalDateTime.now());
    }
}
