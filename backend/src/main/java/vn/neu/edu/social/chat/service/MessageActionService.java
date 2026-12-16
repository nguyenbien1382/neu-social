package vn.neu.edu.social.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.MessageResponse;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.entity.MessageHidden;
import vn.neu.edu.social.chat.entity.MessageHiddenId;
import vn.neu.edu.social.chat.entity.MessageReaction;
import vn.neu.edu.social.chat.entity.MessageReactionId;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.repository.MessageReactionRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.social.service.SocialGuard;

import java.time.LocalDateTime;
import java.util.List;

/** What a member can do to an existing message: recall, delete for me, pin, react. */
@Service
@RequiredArgsConstructor
public class MessageActionService {

    private final MessageRepository messageRepository;
    private final MessageReactionRepository reactionRepository;
    private final MessageHiddenRepository hiddenRepository;
    private final ConversationMemberRepository memberRepository;
    private final ChatAccess chatAccess;
    private final ChatAssembler assembler;
    private final SocialGuard socialGuard;
    private final RealtimePublisher publisher;

    // ---------- recall for everyone / delete for me ----------

    /** Only the sender can recall. Everyone then sees "Tin nhắn đã bị thu hồi". */
    @Transactional
    public void recall(AuthUser me, Long messageId) {
        Message m = chatAccess.requireMessage(messageId, me.id());
        chatAccess.requireNotBlockedInDirect(m.getConversationId(), me.id());
        chatAccess.requireDirectPeerActive(m.getConversationId(), me.id());
        if (!m.getSenderId().equals(me.id())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn chỉ có thể thu hồi tin nhắn của mình");
        }
        if (m.isHidden()) {
            throw bad("Tin nhắn đã bị quản trị viên ẩn");
        }
        if (m.isRecalled()) return;
        m.setRecalledAt(LocalDateTime.now());
        m.setPinnedAt(null);
        m.setPinnedBy(null);
        reactionRepository.deleteAllOfMessage(messageId);
        notifyMembers(m);
    }

    /** Removes the message from my view only. */
    @Transactional
    public void hideForMe(AuthUser me, Long messageId) {
        Message m = chatAccess.requireMessage(messageId, me.id());
        hiddenRepository.insertIgnore(messageId, me.id());
        publisher.publish(List.of(me.id()), RealtimeEvent.message(m.getConversationId()));  // my other tabs
    }

    // ---------- pin ----------

    @Transactional
    public void pin(AuthUser me, Long messageId) {
        Message m = chatAccess.requireMessage(messageId, me.id());
        chatAccess.requireRequestAccepted(chatAccess.requireMember(m.getConversationId(), me.id()));
        chatAccess.requireNotBlockedInDirect(m.getConversationId(), me.id());
        chatAccess.requireDirectPeerActive(m.getConversationId(), me.id());
        if (m.isGone()) throw bad("Không thể ghim tin nhắn đã bị thu hồi");
        if (m.isPinned()) return;
        m.setPinnedAt(LocalDateTime.now());
        m.setPinnedBy(me.id());
        notifyMembers(m);
    }

    @Transactional
    public void unpin(AuthUser me, Long messageId) {
        Message m = chatAccess.requireMessage(messageId, me.id());
        chatAccess.requireRequestAccepted(chatAccess.requireMember(m.getConversationId(), me.id()));
        chatAccess.requireNotBlockedInDirect(m.getConversationId(), me.id());
        chatAccess.requireDirectPeerActive(m.getConversationId(), me.id());
        if (!m.isPinned()) return;
        m.setPinnedAt(null);
        m.setPinnedBy(null);
        notifyMembers(m);
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> pinned(AuthUser me, Long conversationId) {
        ConversationMember member = chatAccess.requireMember(conversationId, me.id());
        LocalDateTime since = chatAccess.historyStart(member);
        long afterId = chatAccess.clearedAfterId(member);
        List<Message> pins = messageRepository.findVisiblePinned(conversationId, me.id(), afterId, since);
        return assembler.toMessages(pins, me, since, afterId);
    }

    // ---------- reactions ----------

    /** One reaction per person: choosing another emoji replaces the old one. */
    @Transactional
    public void react(AuthUser me, Long messageId, String emoji) {
        socialGuard.requireActive(me.id());
        Message m = chatAccess.requireMessage(messageId, me.id());
        chatAccess.requireRequestAccepted(chatAccess.requireMember(m.getConversationId(), me.id()));
        chatAccess.requireNotBlockedInDirect(m.getConversationId(), me.id());
        chatAccess.requireDirectPeerActive(m.getConversationId(), me.id());
        if (m.isGone()) throw bad("Không thể bày tỏ cảm xúc với tin nhắn đã bị thu hồi");

        String value = emoji.trim();
        reactionRepository.findById(new MessageReactionId(messageId, me.id())).ifPresentOrElse(
                r -> r.setEmoji(value),
                () -> reactionRepository.save(new MessageReaction(messageId, me.id(), value)));
        notifyMembers(m);
    }

    @Transactional
    public void unreact(AuthUser me, Long messageId) {
        Message m = chatAccess.requireMessage(messageId, me.id());
        chatAccess.requireRequestAccepted(chatAccess.requireMember(m.getConversationId(), me.id()));
        chatAccess.requireNotBlockedInDirect(m.getConversationId(), me.id());
        chatAccess.requireDirectPeerActive(m.getConversationId(), me.id());
        MessageReactionId id = new MessageReactionId(messageId, me.id());
        if (reactionRepository.deleteIfExists(id) > 0) {
            notifyMembers(m);
        }
    }

    // ---------- helpers ----------

    private void notifyMembers(Message m) {
        publisher.publish(memberRepository.findAccountIds(m.getConversationId()),
                RealtimeEvent.message(m.getConversationId()));
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
