package vn.neu.edu.social.chat.dto;

import vn.neu.edu.social.post.dto.AttachmentItem;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;
import java.util.List;

/** For a recalled or admin-hidden message content, file, post and reactions are always empty. */
public record MessageResponse(Long id, Long conversationId, UserCard sender, String type,
                              String content,
                              AttachmentItem file,              // FILE only
                              PostResponse post,                // POST only; null = no longer available
                              LocalDateTime createdAt, boolean mine,
                              boolean recalled, boolean forwarded, boolean pinned,
                              ReplyPreview replyTo,             // null = not a reply
                              List<ReactionItem> reactions,
                              boolean edited,                   // the sender changed the text
                              boolean hiddenByAdmin) {}         // hidden after a report
