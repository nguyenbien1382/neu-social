package vn.neu.edu.social.course.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.io.Serializable;
import java.time.LocalDateTime;

/** A student follows a course: public posts about it reach their feed. */
@Entity
@Table(name = "course_follows")
@Getter @NoArgsConstructor
public class CourseFollow {

    @EmbeddedId
    private Id id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public CourseFollow(Long accountId, Long courseId) {
        this.id = new Id(accountId, courseId);
    }

    @Embeddable
    @Getter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class Id implements Serializable {
        @Column(name = "account_id")
        private Long accountId;
        @Column(name = "course_id")
        private Long courseId;
    }
}
