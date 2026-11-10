package vn.neu.edu.social.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Embeddable
@Data @NoArgsConstructor @AllArgsConstructor
public class MessageReactionId implements Serializable {
    @Column(name = "message_id")
    private Long messageId;
    @Column(name = "account_id")
    private Long accountId;
}
