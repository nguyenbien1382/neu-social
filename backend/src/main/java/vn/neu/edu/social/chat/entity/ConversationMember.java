package vn.neu.edu.social.chat.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "conversation_members")
@Getter @Setter @NoArgsConstructor
public class ConversationMember {

    @EmbeddedId
    private ConversationMemberId id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConversationRole role;

    @Column(name = "last_read_at")
    private LocalDateTime lastReadAt;

    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    @Column(name = "is_muted", nullable = false)
    private boolean muted = false;

    /** A direct chat someone who is not my friend started: it waits in "Tin nhắn chờ" until I accept or reply. */
    @Column(name = "request_pending", nullable = false)
    private boolean requestPending = false;

    /** Direct chat cleared "for me": messages with id <= clearedMessageId are hidden from this member. */
    @Column(name = "cleared_at")
    private LocalDateTime clearedAt;

    @Column(name = "cleared_message_id")
    private Long clearedMessageId;

    @CreationTimestamp
    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    public ConversationMember(Long conversationId, Long accountId, ConversationRole role) {
        this.id = new ConversationMemberId(conversationId, accountId);
        this.role = role;
    }
}
