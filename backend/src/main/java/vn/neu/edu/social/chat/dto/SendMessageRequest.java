package vn.neu.edu.social.chat.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.neu.edu.social.chat.entity.MessageType;

public record SendMessageRequest(@NotNull MessageType type,
                                 @Size(max = 5000) String content,
                                 Long fileId,
                                 Long postId,
                                 Long replyToId) {}               // optional: the message being answered
