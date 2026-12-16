package vn.neu.edu.social.chat.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.chat.entity.Conversation;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/** A group chat only shows a member what was sent after they joined; a direct chat shows everything. */
@ExtendWith(MockitoExtension.class)
class ChatAccessTest {

    private static final Long ME = 1L;
    private static final Long CONVERSATION = 10L;
    private static final Long MESSAGE = 100L;
    private static final LocalDateTime JOINED = LocalDateTime.of(2026, 11, 10, 12, 0);

    @Mock ConversationMemberRepository memberRepository;
    @Mock ConversationRepository conversationRepository;
    @Mock MessageRepository messageRepository;
    @Mock MessageHiddenRepository hiddenRepository;
    @Mock SocialGuard socialGuard;
    @InjectMocks ChatAccess chatAccess;

    private void setUp(ConversationType type, LocalDateTime sentAt) {
        Conversation c = new Conversation();
        c.setType(type);
        when(conversationRepository.findById(CONVERSATION)).thenReturn(Optional.of(c));

        ConversationMember member = new ConversationMember(CONVERSATION, ME, ConversationRole.MEMBER);
        member.setJoinedAt(JOINED);
        when(memberRepository.findById(new ConversationMemberId(CONVERSATION, ME))).thenReturn(Optional.of(member));

        Message m = new Message();
        m.setConversationId(CONVERSATION);
        m.setCreatedAt(sentAt);
        when(messageRepository.findById(MESSAGE)).thenReturn(Optional.of(m));
    }

    @Test
    void groupChat_messageFromBeforeIJoined_isNotFound() {
        setUp(ConversationType.GROUP, JOINED.minusMinutes(1));

        AppException e = assertThrows(AppException.class, () -> chatAccess.requireMessage(MESSAGE, ME));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void groupChat_messageSentWhenIJoined_isVisible() {
        setUp(ConversationType.GROUP, JOINED);

        assertEquals(JOINED, chatAccess.requireMessage(MESSAGE, ME).getCreatedAt());
    }

    @Test
    void directChat_showsTheWholeHistory() {
        setUp(ConversationType.DIRECT, JOINED.minusDays(30));

        chatAccess.requireMessage(MESSAGE, ME);       // no exception
        ConversationMember member = memberRepository.findById(new ConversationMemberId(CONVERSATION, ME)).orElseThrow();
        assertSame(ChatAccess.BEGINNING, chatAccess.historyStart(member));
    }

    @Test
    void directChat_whenBlocked_rejectsInteractions() {
        Conversation c = new Conversation();
        c.setType(ConversationType.DIRECT);
        when(conversationRepository.findById(CONVERSATION)).thenReturn(Optional.of(c));
        when(memberRepository.findAccountIds(CONVERSATION)).thenReturn(List.of(ME, 2L));
        when(socialGuard.isBlocked(ME, 2L)).thenReturn(true);

        AppException e = assertThrows(AppException.class,
                () -> chatAccess.requireNotBlockedInDirect(CONVERSATION, ME));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void requireMessage_whenHiddenForMe_isNotFound() {
        setUp(ConversationType.DIRECT, JOINED);
        when(hiddenRepository.existsById(new MessageHiddenId(MESSAGE, ME))).thenReturn(true);

        AppException e = assertThrows(AppException.class, () -> chatAccess.requireMessage(MESSAGE, ME));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void directChat_whenMessageBlocked_rejectsInteractions() {
        Conversation c = new Conversation();
        c.setType(ConversationType.DIRECT);
        when(conversationRepository.findById(CONVERSATION)).thenReturn(Optional.of(c));
        when(memberRepository.findAccountIds(CONVERSATION)).thenReturn(List.of(ME, 2L));
        when(socialGuard.isBlocked(ME, 2L)).thenReturn(false);
        when(socialGuard.isMessageBlocked(ME, 2L)).thenReturn(true);

        AppException e = assertThrows(AppException.class,
                () -> chatAccess.requireNotBlockedInDirect(CONVERSATION, ME));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void directChat_messageAtOrBeforeClearedMessageId_isNotFound() {
        ConversationMember member = new ConversationMember(CONVERSATION, ME, ConversationRole.MEMBER);
        member.setJoinedAt(JOINED);
        member.setClearedMessageId(MESSAGE);
        when(memberRepository.findById(new ConversationMemberId(CONVERSATION, ME))).thenReturn(Optional.of(member));

        Message m = new Message();
        m.setId(MESSAGE);
        m.setConversationId(CONVERSATION);
        m.setCreatedAt(JOINED);
        when(messageRepository.findById(MESSAGE)).thenReturn(Optional.of(m));

        AppException e = assertThrows(AppException.class, () -> chatAccess.requireMessage(MESSAGE, ME));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void directChat_messageAfterClearedMessageId_isVisible() {
        setUp(ConversationType.DIRECT, JOINED);
        ConversationMember member = memberRepository.findById(new ConversationMemberId(CONVERSATION, ME)).orElseThrow();
        member.setClearedMessageId(MESSAGE - 1);
        Message m = messageRepository.findById(MESSAGE).orElseThrow();
        m.setId(MESSAGE);

        assertSame(m, chatAccess.requireMessage(MESSAGE, ME));
    }
}
