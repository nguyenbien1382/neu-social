package vn.neu.edu.social.chat.dto;

import java.time.LocalDateTime;

public record MessagePreview(Long senderId, String senderName, String type, String text,
                             LocalDateTime createdAt) {}
