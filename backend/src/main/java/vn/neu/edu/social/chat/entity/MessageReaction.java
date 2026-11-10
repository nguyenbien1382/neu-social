package vn.neu.edu.social.chat.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "message_reactions")
@Getter @Setter @NoArgsConstructor
public class MessageReaction {

    @EmbeddedId
    private MessageReactionId id;

    @Column(nullable = false, length = 16)
    private String emoji;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MessageReaction(Long messageId, Long accountId, String emoji) {
        this.id = new MessageReactionId(messageId, accountId);
        this.emoji = emoji;
    }
}
