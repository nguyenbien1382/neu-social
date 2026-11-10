package vn.neu.edu.social.chat.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** A message one member deleted "for me". */
@Entity
@Table(name = "message_hidden")
@Getter @Setter @NoArgsConstructor
public class MessageHidden {

    @EmbeddedId
    private MessageHiddenId id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MessageHidden(Long messageId, Long accountId) {
        this.id = new MessageHiddenId(messageId, accountId);
    }
}
