package vn.neu.edu.social.post.entity;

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

/** One person's choice of one option (several rows per person in a multiple-choice poll). */
@Entity
@Table(name = "poll_votes")
@Getter @NoArgsConstructor
public class PollVote {

    @EmbeddedId
    private Id id;

    @Column(name = "poll_id", nullable = false)
    private Long pollId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public PollVote(Long optionId, Long accountId, Long pollId) {
        this.id = new Id(optionId, accountId);
        this.pollId = pollId;
    }

    @Embeddable
    @Getter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class Id implements Serializable {
        @Column(name = "option_id")
        private Long optionId;
        @Column(name = "account_id")
        private Long accountId;
    }
}
