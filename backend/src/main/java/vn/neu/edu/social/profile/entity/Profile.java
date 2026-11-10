package vn.neu.edu.social.profile.entity;

import vn.neu.edu.social.auth.entity.Account;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "profiles")
@Getter @Setter @NoArgsConstructor
public class Profile {

    @Id
    @Column(name = "account_id")
    private Long accountId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "account_id")
    private Account account;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "student_code", unique = true, length = 20)
    private String studentCode;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(length = 500)
    private String bio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id")
    private Major major;
    // becomes a @ManyToOne Major in Phase 2

    @Column(name = "class_name", length = 50)
    private String className;

    private Short cohort;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProfileVisibility visibility = ProfileVisibility.PUBLIC;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
