package vn.neu.edu.social.chat.dto;

/** The quoted message shown above a reply. */
public record ReplyPreview(Long id, Long senderId, String senderName, String type, String text,
                           boolean recalled) {}
