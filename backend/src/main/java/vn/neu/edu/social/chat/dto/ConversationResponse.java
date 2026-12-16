package vn.neu.edu.social.chat.dto;

import vn.neu.edu.social.social.dto.UserCard;

import java.util.List;

public record ConversationResponse(Long id, String type, String name, String avatarUrl,
                                   UserCard otherUser,          // DIRECT only
                                   int memberCount, String myRole, boolean muted,
                                   long unreadCount, MessagePreview lastMessage,
                                   List<UserCard> memberPreviews,     // GROUP: up to 3 other members, for a default avatar
                                   boolean requestPending,             // a message request I received and have not accepted yet (receiver only)
                                   boolean requestedByMe,              // DIRECT: I sent a request the other side has not accepted yet
                                   boolean blockedByMe,                // DIRECT: I full-profile-blocked otherUser
                                   boolean messageBlockedByMe,         // DIRECT: I message-only-blocked otherUser
                                   boolean chatBlocked,                // DIRECT: messaging is blocked in either direction (profile or message block)
                                   boolean peerActive,                 // DIRECT: otherUser account is ACTIVE
                                   boolean friendWithOther) {}         // DIRECT: I am currently active friends with otherUser
