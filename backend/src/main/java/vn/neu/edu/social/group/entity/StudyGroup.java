package vn.neu.edu.social.group.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.neu.edu.social.profile.entity.Course;
import vn.neu.edu.social.profile.entity.Major;

import java.time.LocalDateTime;

@Entity
@Table(name = "study_groups")
@Getter @Setter @NoArgsConstructor
public class StudyGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id")
    private Major major;

    private Short cohort;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupPrivacy privacy = GroupPrivacy.PUBLIC;

    @Column(name = "requires_approval", nullable = false)
    private boolean requiresApproval = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupStatus status = GroupStatus.ACTIVE;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
