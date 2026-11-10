package vn.neu.edu.social.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationMemberId;
import vn.neu.edu.social.chat.entity.ConversationRole;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;

@Component
@RequiredArgsConstructor
public class ChatAccess {

    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;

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

    /** A message in a conversation I belong to; anything else is 404. */
    public Message requireMessage(Long messageId, Long me) {
        Message m = messageRepository.findById(messageId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy tin nhắn"));
        if (!memberRepository.existsById(new ConversationMemberId(m.getConversationId(), me))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy tin nhắn");
        }
        return m;
    }
}
