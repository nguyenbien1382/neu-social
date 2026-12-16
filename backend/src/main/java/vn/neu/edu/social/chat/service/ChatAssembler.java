package vn.neu.edu.social.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.ConversationResponse;
import vn.neu.edu.social.chat.dto.MessagePreview;
import vn.neu.edu.social.chat.dto.MessageResponse;
import vn.neu.edu.social.chat.dto.ReactionItem;
import vn.neu.edu.social.chat.dto.ReplyPreview;
import vn.neu.edu.social.chat.entity.Conversation;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.entity.MessageReaction;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.repository.MessageReactionRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.post.dto.AttachmentItem;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostAssembler;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ChatAssembler {

    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final MessageHiddenRepository hiddenRepository;
    private final MessageReactionRepository reactionRepository;
    private final PostRepository postRepository;
    private final PostAccessPolicy postAccessPolicy;
    private final PostAssembler postAssembler;
    private final SocialGuard socialGuard;
    private final UserCardMapper userCards;
    private final FileStorageService fileStorageService;

    // ---------- conversations ----------

    public ConversationResponse toResponse(Conversation c, Long me) {
        return toResponses(List.of(c), me).get(0);
    }

    public List<ConversationResponse> toResponses(List<Conversation> conversations, Long me) {
        if (conversations.isEmpty()) return List.of();
        List<Long> ids = conversations.stream().map(Conversation::getId).toList();

        Map<Long, List<ConversationMember>> members = memberRepository.findByIdConversationIdIn(ids)
                .stream().collect(Collectors.groupingBy(m -> m.getId().getConversationId()));
        Map<Long, Message> latest = messageRepository.findLatest(ids, me, ConversationType.GROUP).stream()
                .collect(Collectors.toMap(Message::getConversationId, m -> m));
        Map<Long, Long> unread = messageRepository.countUnread(me, ids, ConversationType.GROUP).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));

        Set<Long> accountIds = new HashSet<>();
        latest.values().forEach(m -> accountIds.add(m.getSenderId()));
        members.values().forEach(list -> list.forEach(m -> accountIds.add(m.getId().getAccountId())));
        Map<Long, UserCard> cards = userCards.load(accountIds);

        return conversations.stream().map(c -> {
            List<ConversationMember> list = members.getOrDefault(c.getId(), List.of());
            ConversationMember mine = list.stream()
                    .filter(m -> m.getId().getAccountId().equals(me)).findFirst().orElse(null);

            UserCard other = null;
            if (c.getType() == ConversationType.DIRECT) {
                other = list.stream().map(m -> m.getId().getAccountId())
                        .filter(id -> !id.equals(me)).findFirst()
                        .map(id -> card(cards, id)).orElse(null);
            }
            String name = (other != null) ? other.fullName() : c.getName();
            String avatar = (other != null) ? other.avatarUrl() : c.getAvatarUrl();
            List<UserCard> previews = (c.getType() == ConversationType.GROUP)
                    ? list.stream().map(m -> m.getId().getAccountId())
                            .filter(id -> !id.equals(me)).limit(3)
                            .map(id -> card(cards, id)).toList()
                    : List.of();

            boolean direct = c.getType() == ConversationType.DIRECT;
            Long otherId = (direct && other != null) ? other.id() : null;
            boolean blockedByMe = otherId != null && socialGuard.hasBlocked(me, otherId);
            boolean messageBlockedByMe = otherId != null && socialGuard.hasBlockedMessages(me, otherId);
            boolean chatBlocked = otherId != null && socialGuard.isChatBlocked(me, otherId);
            boolean peerActive = !direct || (otherId != null && socialGuard.isActive(otherId));
            boolean friendWithOther = otherId != null && peerActive && socialGuard.areFriends(me, otherId);

            return new ConversationResponse(c.getId(), c.getType().name(), name, avatar, other,
                    list.size(),
                    mine == null ? null : mine.getRole().name(),
                    mine != null && mine.isMuted(),
                    unread.getOrDefault(c.getId(), 0L),
                    preview(latest.get(c.getId()), cards),
                    previews,
                    mine != null && mine.isRequestPending(),
                    direct && list.stream().anyMatch(m ->
                            !m.getId().getAccountId().equals(me) && m.isRequestPending()),
                    blockedByMe,
                    messageBlockedByMe,
                    chatBlocked,
                    peerActive,
                    friendWithOther);
        }).toList();
    }

    private MessagePreview preview(Message m, Map<Long, UserCard> cards) {
        if (m == null) return null;
        String text = m.isRecalled() ? "Tin nhắn đã bị thu hồi"
                : m.isHidden() ? "Tin nhắn đã bị quản trị viên ẩn" : switch (m.getMessageType()) {
            case TEXT -> shorten(m.getContent());
            case FILE -> "Đã gửi một tệp đính kèm";
            case POST -> "Đã chia sẻ một bài viết";
        };
        return new MessagePreview(m.getSenderId(), card(cards, m.getSenderId()).fullName(),
                m.getMessageType().name(), text, m.getCreatedAt());
    }

    // ---------- messages ----------

    /**
     * since = the viewer's {@link ChatAccess#historyStart}: a reply can quote a message from before the
     * viewer joined the group chat, and that quote must not show its text.
     */
    public List<MessageResponse> toMessages(List<Message> messages, AuthUser viewer, LocalDateTime since) {
        return toMessages(messages, viewer, since, 0L);
    }

    public List<MessageResponse> toMessages(List<Message> messages, AuthUser viewer, LocalDateTime since, long afterId) {
        if (messages.isEmpty()) return List.of();
        List<Long> ids = messages.stream().map(Message::getId).toList();

        // Quoted messages of replies (always in the same conversation)
        Set<Long> replyIds = messages.stream().map(Message::getReplyToId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Message> quoted = replyIds.isEmpty() ? Map.of()
                : messageRepository.findAllById(replyIds).stream()
                        .collect(Collectors.toMap(Message::getId, m -> m));
        Set<Long> hiddenReplies = replyIds.isEmpty() ? Set.of()
                : new HashSet<>(hiddenRepository.findHiddenMessageIds(viewer.id(), replyIds));

        Set<Long> accountIds = messages.stream().map(Message::getSenderId).collect(Collectors.toSet());
        quoted.values().stream()
                .filter(q -> !q.getCreatedAt().isBefore(since)
                        && (afterId <= 0 || q.getId() == null || q.getId() > afterId)
                        && !hiddenReplies.contains(q.getId()))
                .forEach(q -> accountIds.add(q.getSenderId()));
        Map<Long, UserCard> cards = userCards.load(accountIds);

        // Shared posts, kept only if this viewer may still see them
        Set<Long> postIds = messages.stream().filter(m -> !m.isGone()).map(Message::getPostId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        List<Post> viewable = postRepository.findAllById(postIds).stream()
                .filter(p -> postAccessPolicy.canView(viewer, p)).toList();
        Map<Long, PostResponse> posts = postAssembler.toResponses(viewable, viewer).stream()
                .collect(Collectors.toMap(PostResponse::id, p -> p));

        Map<Long, List<MessageReaction>> reactions = reactionRepository.findByIdMessageIdIn(ids).stream()
                .collect(Collectors.groupingBy(r -> r.getId().getMessageId()));

        return messages.stream().map(m -> {
            boolean recalled = m.isRecalled();
            boolean gone = m.isGone();
            StoredFile f = gone ? null : m.getFile();
            AttachmentItem file = (f == null) ? null
                    : new AttachmentItem(f.getId(), f.getFileType().name(), f.getOriginalName(),
                                         f.getSize(), fileStorageService.publicUrl(f));
            Message q = m.getReplyToId() == null ? null : quoted.get(m.getReplyToId());
            boolean clearedQuote = q != null && afterId > 0 && q.getId() != null && q.getId() <= afterId;
            return new MessageResponse(m.getId(), m.getConversationId(), card(cards, m.getSenderId()),
                    m.getMessageType().name(),
                    gone ? null : m.getContent(),
                    file,
                    gone || m.getPostId() == null ? null : posts.get(m.getPostId()),
                    m.getCreatedAt(), m.getSenderId().equals(viewer.id()),
                    recalled, m.isForwarded(), m.isPinned(),
                    q == null ? null : quote(q, cards, since, hiddenReplies.contains(q.getId()) || clearedQuote),
                    gone ? List.of() : summarize(reactions.getOrDefault(m.getId(), List.of()), viewer.id()),
                    m.getEditedAt() != null && !gone,
                    m.isHidden() && !recalled);
        }).toList();
    }

    private ReplyPreview quote(Message q, Map<Long, UserCard> cards, LocalDateTime since, boolean hiddenForMe) {
        if (q.getCreatedAt().isBefore(since)) {
            return new ReplyPreview(null, null, null, null, "Tin nhắn trước khi bạn tham gia nhóm", false);
        }
        if (hiddenForMe) {
            return new ReplyPreview(null, null, null, null, "Bạn đã xóa tin nhắn này", true);
        }
        String text = q.isRecalled() ? "Tin nhắn đã bị thu hồi"
                : q.isHidden() ? "Tin nhắn đã bị quản trị viên ẩn" : switch (q.getMessageType()) {
            case TEXT -> shorten(q.getContent());
            case FILE -> q.getFile() != null && q.getFile().getFileType() == FileType.IMAGE
                    ? "[Hình ảnh]" : "[Tệp] " + (q.getFile() == null ? "" : q.getFile().getOriginalName());
            case POST -> "[Bài viết]";
        };
        return new ReplyPreview(q.getId(), q.getSenderId(), card(cards, q.getSenderId()).fullName(),
                q.getMessageType().name(), text, q.isGone());
    }

    /** Groups reactions by emoji, most used first. */
    private List<ReactionItem> summarize(List<MessageReaction> list, Long me) {
        Map<String, List<MessageReaction>> byEmoji = list.stream()
                .collect(Collectors.groupingBy(MessageReaction::getEmoji, LinkedHashMap::new, Collectors.toList()));
        return byEmoji.entrySet().stream()
                .map(e -> new ReactionItem(e.getKey(), e.getValue().size(),
                        e.getValue().stream().anyMatch(r -> r.getId().getAccountId().equals(me))))
                .sorted(Comparator.comparingLong(ReactionItem::count).reversed())
                .toList();
    }

    private String shorten(String text) {
        return text.length() > 80 ? text.substring(0, 80) + "…" : text;
    }

    private UserCard card(Map<Long, UserCard> cards, Long id) {
        UserCard c = cards.get(id);
        return c != null ? c : new UserCard(id, "Người dùng", null);   // locked account
    }
}
