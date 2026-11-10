package vn.neu.edu.social.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Embeddable
@Data @NoArgsConstructor @AllArgsConstructor
public class ConversationMemberId implements Serializable {
    @Column(name = "conversation_id")
    private Long conversationId;
    @Column(name = "account_id")
    private Long accountId;
}
