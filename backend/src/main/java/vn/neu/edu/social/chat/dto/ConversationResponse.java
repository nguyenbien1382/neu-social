package vn.neu.edu.social.chat.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.util.List;

public record ConversationResponse(Long id, String type, String name, String avatarUrl,
                                   UserCard otherUser,          // DIRECT only
                                   int memberCount, String myRole, boolean muted,
                                   long unreadCount, MessagePreview lastMessage,
                                   List<UserCard> memberPreviews,     // GROUP: up to 3 other members, for a default avatar
                                   boolean requestPending,             // a message request I received and have not accepted yet (receiver only)
                                   boolean requestedByMe) {}           // DIRECT: I sent a request the other side has not accepted yet
