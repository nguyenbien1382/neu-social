package vn.neu.edu.social.social.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.group.repository.GroupInviteRepository;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.entity.Friendship;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.repository.FollowRepository;
import vn.neu.edu.social.social.repository.FriendshipRepository;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Blocking drops follows, group invites and pending friend requests, but keeps an accepted friendship. */
@ExtendWith(MockitoExtension.class)
class BlockServiceTest {

    private static final Long ME = 1L;
    private static final Long OTHER = 2L;

    @Mock BlockRepository blockRepository;
    @Mock FollowRepository followRepository;
    @Mock FriendshipRepository friendshipRepository;
    @Mock GroupInviteRepository groupInviteRepository;
    @Mock NotificationService notificationService;
    @Mock AccountRepository accountRepository;
    @Mock UserCardMapper userCards;
    @InjectMocks BlockService service;

    private Friendship friendship(Long sender, Long receiver, FriendshipStatus status) {
        Friendship f = new Friendship();
        f.setSenderId(sender);
        f.setReceiverId(receiver);
        f.setStatus(status);
        return f;
    }

    private void newBlock() {
        when(accountRepository.existsById(OTHER)).thenReturn(true);
        when(blockRepository.insertIgnore(ME, OTHER)).thenReturn(1);
    }

    @Test
    void block_dropsTheirPendingRequestAndItsNotification() {
        newBlock();
        Friendship theirs = friendship(OTHER, ME, FriendshipStatus.PENDING);
        when(friendshipRepository.findBetween(ME, OTHER)).thenReturn(Optional.of(theirs));

        service.block(ME, OTHER);

        verify(followRepository).deleteBetween(ME, OTHER);
        verify(groupInviteRepository).deleteBetween(ME, OTHER);
        verify(friendshipRepository).delete(theirs);
        verify(notificationService).removeFriendRequest(ME, OTHER);   // I was the receiver
    }

    @Test
    void block_dropsMyPendingRequestToo() {
        newBlock();
        Friendship mine = friendship(ME, OTHER, FriendshipStatus.PENDING);
        when(friendshipRepository.findBetween(ME, OTHER)).thenReturn(Optional.of(mine));

        service.block(ME, OTHER);

        verify(friendshipRepository).delete(mine);
        verify(notificationService).removeFriendRequest(OTHER, ME);
    }

    @Test
    void block_keepsAnAcceptedFriendship() {
        newBlock();
        when(friendshipRepository.findBetween(ME, OTHER))
                .thenReturn(Optional.of(friendship(ME, OTHER, FriendshipStatus.ACCEPTED)));

        service.block(ME, OTHER);

        verify(friendshipRepository, never()).delete(any());
        verifyNoInteractions(notificationService);
    }
}
