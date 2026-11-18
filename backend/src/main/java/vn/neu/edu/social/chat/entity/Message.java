package vn.neu.edu.social.chat.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.neu.edu.social.file.entity.StoredFile;

import java.time.LocalDateTime;

@Entity
@Table(name = "messages")
@Getter @Setter @NoArgsConstructor
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false)
    private Long conversationId;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    private StoredFile file;

    @Column(name = "post_id")
    private Long postId;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 20)
    private MessageType messageType;

    @Column(columnDefinition = "text")
    private String content;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "reply_to_id")
    private Long replyToId;

    @Column(name = "is_forwarded", nullable = false)
    private boolean forwarded = false;

    /** Recalled for everyone: the row stays (the CHECK constraint needs its data) but is never shown. */
    @Column(name = "recalled_at")
    private LocalDateTime recalledAt;

    @Column(name = "pinned_at")
    private LocalDateTime pinnedAt;

    @Column(name = "pinned_by")
    private Long pinnedBy;

    @Column(name = "edited_at")
    private LocalDateTime editedAt;

    /** Hidden by an admin after a report: like a recall, but shown as "hidden" and reversible. */
    @Column(name = "hidden_at")
    private LocalDateTime hiddenAt;

    public boolean isRecalled() { return recalledAt != null; }

    public boolean isHidden() { return hiddenAt != null; }

    /** Recalled or hidden: content, file, post and reactions are no longer shown. */
    public boolean isGone() { return recalledAt != null || hiddenAt != null; }

    public boolean isPinned() { return pinnedAt != null; }
}
