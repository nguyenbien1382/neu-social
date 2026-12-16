package vn.neu.edu.social.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationMemberId;
import vn.neu.edu.social.chat.entity.ConversationRole;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.entity.MessageHiddenId;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.ConversationRepository;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.social.service.SocialGuard;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class ChatAccess {

    /** "No lower bound": direct chats show their whole history. */
    public static final LocalDateTime BEGINNING = LocalDateTime.of(1970, 1, 1, 0, 0);

    private final ConversationMemberRepository memberRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final MessageHiddenRepository hiddenRepository;
    private final SocialGuard socialGuard;

    /** Non-members get 404, so they can't tell whether the conversation exists. */
    public ConversationMember requireMember(Long conversationId, Long me) {
        return memberRepository.findById(new ConversationMemberId(conversationId, me))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND,
                        "Không tìm thấy cuộc trò chuyện"));
    }

    public ConversationMember requireAdmin(Long conversationId, Long me) {
        ConversationMember m = requireMember(conversationId, me);
        if (m.getRole() != ConversationRole.ADMIN) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ quản trị viên nhóm chat mới được thực hiện");
        }
        return m;
    }

    /** True if this is a DIRECT conversation and there is a profile block or message-only block between me and the other person. */
    public boolean isBlockedInDirect(Long conversationId, Long me) {
        boolean direct = conversationRepository.findById(conversationId)
                .map(c -> c.getType() == ConversationType.DIRECT)
                .orElse(false);
        if (!direct) return false;
        return memberRepository.findAccountIds(conversationId).stream()
                .anyMatch(id -> !id.equals(me)
                        && (socialGuard.isBlocked(me, id) || socialGuard.isMessageBlocked(me, id)));
    }

    /** Rejects write/interaction actions in a DIRECT chat when either side has blocked the other. */
    public void requireNotBlockedInDirect(Long conversationId, Long me) {
        if (isBlockedInDirect(conversationId, me)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không thể tương tác với người dùng này");
        }
    }

    /** Rejects write/interaction actions in a DIRECT chat when the other participant is not ACTIVE. */
    public void requireDirectPeerActive(Long conversationId, Long me) {
        boolean direct = conversationRepository.findById(conversationId)
                .map(c -> c.getType() == ConversationType.DIRECT)
                .orElse(false);
        if (!direct) return;
        boolean inactive = memberRepository.findAccountIds(conversationId).stream()
                .filter(id -> !id.equals(me))
                .anyMatch(id -> !socialGuard.isActive(id));
        if (inactive) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không thể tương tác với người dùng này");
        }
    }

    /** Rejects interaction actions while a message request has not been accepted yet. */
    public void requireRequestAccepted(ConversationMember member) {
        if (member.isRequestPending()) {
            throw new AppException(HttpStatus.FORBIDDEN, "Hãy chấp nhận tin nhắn chờ trước khi tương tác");
        }
    }

    /**
     * The oldest point of the conversation this member may see. In a group chat that is when they
     * joined (someone added later does not get the earlier history); a direct chat shows everything.
     */
    public LocalDateTime historyStart(ConversationMember member) {
        boolean group = conversationRepository.findById(member.getId().getConversationId())
                .map(c -> c.getType() == ConversationType.GROUP)
                .orElse(false);
        return group ? member.getJoinedAt() : BEGINNING;
    }

    /** Message id boundary for direct chat "Xóa đoạn chat phía tôi" (0 means nothing cleared). */
    public long clearedAfterId(ConversationMember member) {
        return member.getClearedMessageId() == null ? 0L : member.getClearedMessageId();
    }

    /** Was this message sent at a time the member may see? */
    public boolean canSee(ConversationMember member, Message m) {
        if (member.getClearedMessageId() != null && m.getId() != null && m.getId() <= member.getClearedMessageId()) {
            return false;
        }
        return !m.getCreatedAt().isBefore(historyStart(member));
    }

    /** A message I may see, in a conversation I belong to and not deleted "for me"; anything else is 404. */
    public Message requireMessage(Long messageId, Long me) {
        Message m = messageRepository.findById(messageId).orElseThrow(this::messageNotFound);
        ConversationMember member = memberRepository.findById(new ConversationMemberId(m.getConversationId(), me))
                .orElseThrow(this::messageNotFound);
        if (!canSee(member, m) || hiddenRepository.existsById(new MessageHiddenId(messageId, me))) {
            throw messageNotFound();     // sent before I joined this group chat, or hidden for me
        }
        return m;
    }

    private AppException messageNotFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy tin nhắn");
    }
}
