package vn.neu.edu.social.social.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.entity.Friendship;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.FriendshipRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** UC02: friend requests. */
@ExtendWith(MockitoExtension.class)
class FriendshipServiceTest {

    private static final Long ME = 1L;
    private static final Long OTHER = 2L;

    @Mock FriendshipRepository friendshipRepository;
    @Mock SocialGuard socialGuard;
    @Mock NotificationService notificationService;
    @Mock UserCardMapper userCards;
    @Mock vn.neu.edu.social.chat.repository.ConversationMemberRepository conversationMemberRepository;
    @InjectMocks FriendshipService service;

    private Friendship friendship(Long sender, Long receiver, FriendshipStatus status) {
        Friendship f = new Friendship();
        f.setSenderId(sender);
        f.setReceiverId(receiver);
        f.setStatus(status);
        return f;
    }

    @Test
    void sendRequest_savesPendingRequestAndNotifiesReceiver() {
        when(friendshipRepository.findBetween(ME, OTHER)).thenReturn(Optional.empty());

        service.sendRequest(ME, OTHER);

        ArgumentCaptor<Friendship> saved = ArgumentCaptor.forClass(Friendship.class);
        verify(friendshipRepository).save(saved.capture());
        assertEquals(ME, saved.getValue().getSenderId());
        assertEquals(OTHER, saved.getValue().getReceiverId());
        verify(notificationService).notify(eq(OTHER), eq(ME), eq(NotificationType.FRIEND_REQUEST),
                any(), any(), any());
    }

    @Test
    void sendRequest_twice_isRejected() {
        when(friendshipRepository.findBetween(ME, OTHER))
                .thenReturn(Optional.of(friendship(ME, OTHER, FriendshipStatus.PENDING)));

        AppException e = assertThrows(AppException.class, () -> service.sendRequest(ME, OTHER));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    @Test
    void sendRequest_whenTheyAlreadyAskedMe_makesUsFriends() {
        Friendship theirs = friendship(OTHER, ME, FriendshipStatus.PENDING);
        when(friendshipRepository.findBetween(ME, OTHER)).thenReturn(Optional.of(theirs));

        service.sendRequest(ME, OTHER);

        assertEquals(FriendshipStatus.ACCEPTED, theirs.getStatus());
    }

    @Test
    void sendRequest_toAFriend_isRejected() {
        when(friendshipRepository.findBetween(ME, OTHER))
                .thenReturn(Optional.of(friendship(OTHER, ME, FriendshipStatus.ACCEPTED)));

        AppException e = assertThrows(AppException.class, () -> service.sendRequest(ME, OTHER));

        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    @Test
    void sendRequest_toSomeoneWhoBlockedMe_stopsBeforeTouchingTheDatabase() {
        doThrow(new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"))
                .when(socialGuard).requireReachable(ME, OTHER);

        assertThrows(AppException.class, () -> service.sendRequest(ME, OTHER));

        verifyNoInteractions(friendshipRepository);
    }

    @Test
    void unfriend_whenNotFriends_isNotFound() {
        when(friendshipRepository.findBetween(ME, OTHER))
                .thenReturn(Optional.of(friendship(ME, OTHER, FriendshipStatus.PENDING)));

        AppException e = assertThrows(AppException.class, () -> service.unfriend(ME, OTHER));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        verify(friendshipRepository, never()).delete(any());
    }

    @Test
    void accept_whenBlockedEitherWay_isRejectedAndNothingChanges() {
        Friendship theirs = friendship(OTHER, ME, FriendshipStatus.PENDING);
        when(friendshipRepository.findBySenderIdAndReceiverIdAndStatus(OTHER, ME, FriendshipStatus.PENDING))
                .thenReturn(Optional.of(theirs));
        when(socialGuard.isActive(OTHER)).thenReturn(true);
        when(socialGuard.isBlocked(ME, OTHER)).thenReturn(true);

        AppException e = assertThrows(AppException.class, () -> service.accept(ME, OTHER));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        assertEquals(FriendshipStatus.PENDING, theirs.getStatus());
        verifyNoInteractions(notificationService);
    }

    @Test
    void reject_removesFriendRequestNotification() {
        Friendship theirs = friendship(OTHER, ME, FriendshipStatus.PENDING);
        when(friendshipRepository.findBySenderIdAndReceiverIdAndStatus(OTHER, ME, FriendshipStatus.PENDING))
                .thenReturn(Optional.of(theirs));

        service.reject(ME, OTHER);

        verify(friendshipRepository).delete(theirs);
        verify(notificationService).removeFriendRequest(ME, OTHER);
    }

    @Test
    void unfriend_whenBlocked_isNotFound() {
        when(socialGuard.isBlocked(ME, OTHER)).thenReturn(true);

        AppException e = assertThrows(AppException.class, () -> service.unfriend(ME, OTHER));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        verifyNoInteractions(friendshipRepository);
    }
}
