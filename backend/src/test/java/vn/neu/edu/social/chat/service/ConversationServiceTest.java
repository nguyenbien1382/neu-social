package vn.neu.edu.social.chat.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.ConversationResponse;
import vn.neu.edu.social.chat.dto.RenameChatRequest;
import vn.neu.edu.social.chat.entity.Conversation;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationRole;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.ConversationRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.repository.FriendshipRepository;
import vn.neu.edu.social.social.service.BlockService;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    private static final AuthUser ADMIN = new AuthUser(1L, "admin@st.neu.edu.vn", AccountRole.USER);
    private static final AuthUser MEMBER = new AuthUser(2L, "member@st.neu.edu.vn", AccountRole.USER);
    private static final Long GROUP_ID = 55L;

    @Mock ConversationRepository conversationRepository;
    @Mock ConversationMemberRepository memberRepository;
    @Mock MessageRepository messageRepository;
    @Mock ChatAccess chatAccess;
    @Mock ChatAssembler assembler;
    @Mock BlockService blockService;
    @Mock SocialGuard socialGuard;
    @Mock UserCardMapper userCards;
    @Mock RealtimePublisher publisher;
    @Mock FileStorageService fileStorageService;
    @Mock NotificationService notificationService;
    @Mock FriendshipRepository friendshipRepository;
    @Mock AccountRepository accountRepository;
    @InjectMocks ConversationService service;

    @Test
    void deleteGroup_asAdmin_deletesConversationCleansAvatarAndNotifiesAllMembers() {
        Conversation group = new Conversation();
        group.setId(GROUP_ID);
        group.setType(ConversationType.GROUP);
        group.setAvatarUrl("/uploads/images/2026/12/group.png");

        when(conversationRepository.findByIdForUpdate(GROUP_ID)).thenReturn(Optional.of(group));
        when(chatAccess.requireAdmin(GROUP_ID, ADMIN.id()))
                .thenReturn(new ConversationMember(GROUP_ID, ADMIN.id(), ConversationRole.ADMIN));
        when(memberRepository.findAccountIds(GROUP_ID)).thenReturn(List.of(1L, 2L, 3L));

        service.deleteGroup(ADMIN, GROUP_ID);

        assertNull(group.getAvatarUrl());
        verify(notificationService).forgetTargets("CONVERSATION", List.of(GROUP_ID));
        verify(conversationRepository).delete(group);
        verify(fileStorageService).unpublishAvatar("/uploads/images/2026/12/group.png");
        verify(publisher).publish(List.of(1L, 2L, 3L), RealtimeEvent.conversation(GROUP_ID));
    }

    @Test
    void deleteGroup_asNonAdmin_throwsForbidden() {
        Conversation group = new Conversation();
        group.setId(GROUP_ID);
        group.setType(ConversationType.GROUP);

        when(conversationRepository.findByIdForUpdate(GROUP_ID)).thenReturn(Optional.of(group));
        doThrow(new AppException(HttpStatus.FORBIDDEN, "Chỉ quản trị viên nhóm chat mới được thực hiện"))
                .when(chatAccess).requireAdmin(GROUP_ID, MEMBER.id());

        AppException ex = assertThrows(AppException.class, () -> service.deleteGroup(MEMBER, GROUP_ID));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(conversationRepository, never()).delete(group);
        verify(publisher, never()).publish(List.of(), RealtimeEvent.conversation(GROUP_ID));
    }

    @Test
    void deleteGroup_onDirectConversation_throwsBadRequest() {
        Conversation direct = new Conversation();
        direct.setId(GROUP_ID);
        direct.setType(ConversationType.DIRECT);

        when(conversationRepository.findByIdForUpdate(GROUP_ID)).thenReturn(Optional.of(direct));
        when(chatAccess.requireAdmin(GROUP_ID, ADMIN.id()))
                .thenReturn(new ConversationMember(GROUP_ID, ADMIN.id(), ConversationRole.ADMIN));

        AppException ex = assertThrows(AppException.class, () -> service.deleteGroup(ADMIN, GROUP_ID));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(conversationRepository, never()).delete(direct);
    }

    @Test
    void rename_asAdmin_updatesTrimmedNameAndNotifiesMembers() {
        Conversation group = new Conversation();
        group.setId(GROUP_ID);
        group.setType(ConversationType.GROUP);
        group.setName("Old Name");

        ConversationResponse response = new ConversationResponse(
                GROUP_ID, "GROUP", "New Name", null, null, 3, "ADMIN", false, 0, null, List.of(), false, false,
                false, false, false, true, false);

        when(chatAccess.requireAdmin(GROUP_ID, ADMIN.id()))
                .thenReturn(new ConversationMember(GROUP_ID, ADMIN.id(), ConversationRole.ADMIN));
        when(conversationRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
        when(memberRepository.findAccountIds(GROUP_ID)).thenReturn(List.of(1L, 2L, 3L));
        when(assembler.toResponse(group, ADMIN.id())).thenReturn(response);

        ConversationResponse result = service.rename(ADMIN, GROUP_ID, new RenameChatRequest("  New Name  "));

        assertEquals("New Name", group.getName());
        assertEquals("New Name", result.name());
        verify(publisher).publish(List.of(1L, 2L, 3L), RealtimeEvent.conversation(GROUP_ID));
    }

    @Test
    void clearDirect_setsClearedMessageIdAndAdvancesLastRead() {
        Conversation direct = new Conversation();
        direct.setId(GROUP_ID);
        direct.setType(ConversationType.DIRECT);
        ConversationMember mine = new ConversationMember(GROUP_ID, ADMIN.id(), ConversationRole.MEMBER);
        Message latest = new Message();
        latest.setId(99L);
        latest.setCreatedAt(LocalDateTime.of(2026, 12, 16, 10, 0));

        when(conversationRepository.findById(GROUP_ID)).thenReturn(Optional.of(direct));
        when(chatAccess.requireMember(GROUP_ID, ADMIN.id())).thenReturn(mine);
        when(messageRepository.findFirstByConversationIdOrderByIdDesc(GROUP_ID)).thenReturn(Optional.of(latest));

        service.clearDirect(ADMIN, GROUP_ID);

        assertEquals(99L, mine.getClearedMessageId());
        assertEquals(99L, mine.getLastReadMessageId());
        assertEquals(latest.getCreatedAt(), mine.getLastReadAt());
        verify(publisher).publish(List.of(ADMIN.id()), RealtimeEvent.conversation(GROUP_ID));
    }

    @Test
    void clearDirect_onGroupConversation_throwsBadRequest() {
        Conversation group = new Conversation();
        group.setId(GROUP_ID);
        group.setType(ConversationType.GROUP);

        when(conversationRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
        when(chatAccess.requireMember(GROUP_ID, ADMIN.id()))
                .thenReturn(new ConversationMember(GROUP_ID, ADMIN.id(), ConversationRole.ADMIN));

        AppException ex = assertThrows(AppException.class, () -> service.clearDirect(ADMIN, GROUP_ID));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void blockAndUnblockDirectMessages_delegatesToBlockServiceAndNotifiesMembers() {
        Conversation direct = new Conversation();
        direct.setId(GROUP_ID);
        direct.setType(ConversationType.DIRECT);

        when(conversationRepository.findById(GROUP_ID)).thenReturn(Optional.of(direct));
        when(chatAccess.requireMember(GROUP_ID, ADMIN.id()))
                .thenReturn(new ConversationMember(GROUP_ID, ADMIN.id(), ConversationRole.MEMBER));
        when(memberRepository.findAccountIds(GROUP_ID)).thenReturn(List.of(ADMIN.id(), MEMBER.id()));

        service.blockDirectMessages(ADMIN, GROUP_ID);
        verify(blockService).blockMessages(ADMIN.id(), MEMBER.id());

        service.unblockDirectMessages(ADMIN, GROUP_ID);
        verify(blockService).unblockMessages(ADMIN.id(), MEMBER.id());
    }
}
