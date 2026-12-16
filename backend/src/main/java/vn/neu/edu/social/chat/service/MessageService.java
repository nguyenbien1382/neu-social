package vn.neu.edu.social.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.ForwardRequest;
import vn.neu.edu.social.chat.dto.MessageResponse;
import vn.neu.edu.social.chat.dto.SendMessageRequest;
import vn.neu.edu.social.chat.entity.Conversation;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationMemberId;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.entity.MessageHiddenId;
import vn.neu.edu.social.chat.entity.MessageType;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.ConversationRepository;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.service.SocialGuard;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final MessageHiddenRepository hiddenRepository;
    private final ChatAccess chatAccess;
    private final ChatAssembler assembler;
    private final SocialGuard socialGuard;
    private final FileStorageService fileStorageService;
    private final PostLookup postLookup;
    private final PostAccessPolicy postAccessPolicy;
    private final RealtimePublisher publisher;

    /** Where a new message goes, after the "may I write here?" checks. */
    private record Target(Conversation conversation, ConversationMember mine, List<Long> memberIds) {}

    // ---------- UC05 main flow: send ----------

    @Transactional
    public MessageResponse send(AuthUser me, Long conversationId, SendMessageRequest req) {
        Target target = openForWriting(me, conversationId);

        Message m = new Message();
        m.setConversationId(conversationId);
        m.setSenderId(me.id());
        m.setMessageType(req.type());
        String text = (req.content() == null || req.content().isBlank()) ? null : req.content().trim();
        m.setContent(text);

        switch (req.type()) {
            case TEXT -> {
                if (text == null) throw bad("Tin nhắn không được để trống");
            }
            case FILE -> {
                if (req.fileId() == null) throw bad("Thiếu tệp đính kèm");
                m.setFile(fileStorageService.getOwnedFiles(List.of(req.fileId()), me.id()).get(0));
            }
            case POST -> {
                if (req.postId() == null) throw bad("Thiếu bài viết");
                Post post = postLookup.requireViewable(me, req.postId());
                if (post.getPostType() == PostType.SHARE && post.getOriginalPostId() != null) {
                    post = postLookup.requireViewable(me, post.getOriginalPostId());   // share the original
                }
                if (!postAccessPolicy.isShareable(post)) throw bad("Bài viết này không thể chia sẻ");
                m.setPostId(post.getId());
            }
        }

        if (req.replyToId() != null) {
            Message quoted = messageRepository.findById(req.replyToId())
                    .filter(q -> q.getConversationId().equals(conversationId))
                    .filter(q -> chatAccess.canSee(target.mine(), q))     // not from before I joined
                    .filter(q -> !hiddenRepository.existsById(new MessageHiddenId(q.getId(), me.id())))
                    .orElseThrow(() -> bad("Tin nhắn được trả lời không tồn tại"));
            if (quoted.isGone()) throw bad("Không thể trả lời tin nhắn đã bị thu hồi");
            m.setReplyToId(quoted.getId());
        }

        deliver(target, m);
        return assembler.toMessages(List.of(m), me, chatAccess.historyStart(target.mine()),
                chatAccess.clearedAfterId(target.mine())).get(0);
    }

    // ---------- forward ----------

    /** Copies a message into each chosen conversation, marked as forwarded. */
    @Transactional
    public void forward(AuthUser me, Long messageId, ForwardRequest req) {
        socialGuard.requireActive(me.id());
        Message source = chatAccess.requireMessage(messageId, me.id());
        if (source.isGone()) throw bad("Không thể chuyển tiếp tin nhắn đã bị thu hồi");
        if (source.getMessageType() == MessageType.POST && source.getPostId() != null) {
            Post post = postLookup.requireViewable(me, source.getPostId());
            if (!postAccessPolicy.isShareable(post)) {
                throw bad("Bài viết này không thể chia sẻ");
            }
        }

        for (Long conversationId : new LinkedHashSet<>(req.conversationIds())) {
            Target target = openForWriting(me, conversationId, false);
            Message copy = new Message();
            copy.setConversationId(conversationId);
            copy.setSenderId(me.id());
            copy.setMessageType(source.getMessageType());
            copy.setContent(source.getContent());
            copy.setFile(source.getFile());          // members of the target may then download it
            copy.setPostId(source.getPostId());      // each viewer's access is checked when shown
            copy.setForwarded(true);
            deliver(target, copy);
        }
    }

    // ---------- history ----------

    /** Newest first; the frontend shows it bottom-up, so no reversing is needed. */
    @Transactional(readOnly = true)
    public CursorPage<MessageResponse> history(AuthUser me, Long conversationId, Long before, int size) {
        ConversationMember member = chatAccess.requireMember(conversationId, me.id());
        LocalDateTime since = chatAccess.historyStart(member);
        long afterId = chatAccess.clearedAfterId(member);
        List<Message> rows = messageRepository.findHistory(conversationId, me.id(),
                before == null ? Long.MAX_VALUE : before, afterId, since,
                PageRequest.of(0, size + 1));                       // one extra row = "there is more"
        boolean more = rows.size() > size;
        if (more) rows = rows.subList(0, size);
        Long next = more ? rows.get(rows.size() - 1).getId() : null;
        return new CursorPage<>(assembler.toMessages(rows, me, since, afterId), next);
    }

    // ---------- helpers ----------

    private Target openForWriting(AuthUser me, Long conversationId) {
        return openForWriting(me, conversationId, true);
    }

    private Target openForWriting(AuthUser me, Long conversationId, boolean checkSelfActive) {
        if (checkSelfActive) socialGuard.requireActive(me.id());
        if (!memberRepository.existsById(new ConversationMemberId(conversationId, me.id()))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện");
        }
        ConversationRepository.ConversationHeader header = conversationRepository.findHeaderById(conversationId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        // Serialize the very first direct message BEFORE loading entities into L1 so requestPending goes to the true recipient
        Conversation c = (header.getType() == ConversationType.DIRECT && header.getLastMessageAt() == null)
                ? conversationRepository.findByIdForUpdate(conversationId)
                        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"))
                : conversationRepository.findById(conversationId)
                        .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        ConversationMember mine = chatAccess.requireMember(conversationId, me.id());
        List<Long> memberIds = memberRepository.findAccountIds(conversationId);

        if (c.getType() == ConversationType.DIRECT) {
            boolean unreachable = memberIds.stream()
                    .filter(id -> !id.equals(me.id()))
                    .anyMatch(id -> !socialGuard.isActive(id) || socialGuard.isChatBlocked(me.id(), id));
            if (unreachable) {
                throw new AppException(HttpStatus.FORBIDDEN, "Bạn không thể nhắn tin cho người dùng này");
            }
        }
        return new Target(c, mine, memberIds);
    }

    private void deliver(Target target, Message m) {
        boolean firstDirectMessage = target.conversation().getType() == ConversationType.DIRECT
                && target.conversation().getLastMessageAt() == null;
        messageRepository.save(m);
        target.conversation().setLastMessageAt(m.getCreatedAt());
        target.mine().setLastReadAt(m.getCreatedAt());   // writing means I have read the conversation
        target.mine().setLastReadMessageId(m.getId());
        target.mine().setRequestPending(false);          // replying to a message request accepts it
        if (firstDirectMessage) {
            target.memberIds().stream()
                    .filter(id -> !id.equals(m.getSenderId()))
                    .findFirst()
                    .ifPresent(otherId -> {
                        if (!socialGuard.areFriends(m.getSenderId(), otherId)) {
                            memberRepository.findById(new ConversationMemberId(m.getConversationId(), otherId))
                                    .ifPresent(other -> other.setRequestPending(true));
                        }
                    });
        }
        publisher.publish(target.memberIds(), RealtimeEvent.message(m.getConversationId()));
    }

    // ---------- edit ----------

    /** Only the sender, only text, and not once it is recalled or hidden. Everyone sees "đã chỉnh sửa". */
    @Transactional
    public MessageResponse edit(AuthUser me, Long messageId, String content) {
        socialGuard.requireActive(me.id());
        Message m = chatAccess.requireMessage(messageId, me.id());
        chatAccess.requireNotBlockedInDirect(m.getConversationId(), me.id());
        chatAccess.requireDirectPeerActive(m.getConversationId(), me.id());
        if (!m.getSenderId().equals(me.id())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn chỉ có thể chỉnh sửa tin nhắn của mình");
        }
        if (m.getMessageType() != MessageType.TEXT || m.isGone()) {
            throw bad("Không thể chỉnh sửa tin nhắn này");
        }
        String text = content.trim();
        if (!text.equals(m.getContent())) {
            m.setContent(text);
            m.setEditedAt(LocalDateTime.now());
            publisher.publish(memberRepository.findAccountIds(m.getConversationId()),
                    RealtimeEvent.message(m.getConversationId()));
        }
        ConversationMember mine = chatAccess.requireMember(m.getConversationId(), me.id());
        return assembler.toMessages(List.of(m), me, chatAccess.historyStart(mine),
                chatAccess.clearedAfterId(mine)).get(0);
    }

    // ---------- search ----------

    @Transactional(readOnly = true)
    public CursorPage<MessageResponse> search(AuthUser me, Long conversationId, String q, Long before, int size) {
        ConversationMember mine = chatAccess.requireMember(conversationId, me.id());
        String text = q == null ? "" : q.trim().toLowerCase().replaceAll("\\s+", " ");
        if (text.length() < 2) return new CursorPage<>(List.of(), null);
        if (text.length() > 100) text = text.substring(0, 100);
        String pattern = "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_").replace(" ", "%") + "%";
        LocalDateTime since = chatAccess.historyStart(mine);
        long afterId = chatAccess.clearedAfterId(mine);
        List<Message> rows = messageRepository.search(conversationId, me.id(), pattern,
                before == null ? Long.MAX_VALUE : before, afterId, since, size + 1);
        boolean more = rows.size() > size;
        if (more) rows = rows.subList(0, size);
        return new CursorPage<>(assembler.toMessages(rows, me, since, afterId), more ? rows.get(rows.size() - 1).getId() : null);
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
