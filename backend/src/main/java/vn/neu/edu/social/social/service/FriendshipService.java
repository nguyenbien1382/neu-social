package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.entity.Friendship;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.FriendshipRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final SocialGuard socialGuard;
    private final NotificationService notificationService;
    private final UserCardMapper userCards;
    private final ConversationMemberRepository conversationMemberRepository;

    @Transactional
    public void sendRequest(Long me, Long targetId) {
        socialGuard.requireReachable(me, targetId);
        friendshipRepository.lockPair(Math.min(me, targetId), Math.max(me, targetId));
        // Re-verify under pair lock so a concurrent block cannot leave a pending request across a block
        socialGuard.requireReachable(me, targetId);

        Optional<Friendship> existing = friendshipRepository.findBetween(me, targetId);
        if (existing.isPresent()) {
            Friendship f = existing.get();
            if (f.getStatus() == FriendshipStatus.ACCEPTED) {
                throw new AppException(HttpStatus.CONFLICT, "Hai bạn đã là bạn bè");
            }
            if (f.getSenderId().equals(me)) {
                throw new AppException(HttpStatus.CONFLICT, "Bạn đã gửi lời mời cho người này");
            }
            acceptInternal(f);           // they already sent me one: sending back = accepting
            return;
        }

        Friendship f = new Friendship();
        f.setSenderId(me);
        f.setReceiverId(targetId);
        friendshipRepository.save(f);

        notificationService.notify(targetId, me, NotificationType.FRIEND_REQUEST,
                "USER", me, "đã gửi cho bạn lời mời kết bạn");
    }

    @Transactional
    public void cancelRequest(Long me, Long targetId) {
        friendshipRepository.lockPair(Math.min(me, targetId), Math.max(me, targetId));
        friendshipRepository.delete(pending(me, targetId));        // I am the sender
        notificationService.removeFriendRequest(targetId, me);
    }

    @Transactional
    public void accept(Long me, Long senderId) {
        friendshipRepository.lockPair(Math.min(me, senderId), Math.max(me, senderId));
        Friendship f = pending(senderId, me);                      // I am the receiver
        if (!socialGuard.isActive(senderId) || socialGuard.isBlocked(me, senderId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Lời mời không tồn tại hoặc đã được xử lý");
        }
        acceptInternal(f);
    }

    @Transactional
    public void reject(Long me, Long senderId) {
        friendshipRepository.lockPair(Math.min(me, senderId), Math.max(me, senderId));
        friendshipRepository.delete(pending(senderId, me));
        notificationService.removeFriendRequest(me, senderId);
    }

    @Transactional
    public void unfriend(Long me, Long otherId) {
        if (socialGuard.isBlocked(me, otherId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Hai bạn chưa là bạn bè");
        }
        friendshipRepository.lockPair(Math.min(me, otherId), Math.max(me, otherId));
        if (socialGuard.isBlocked(me, otherId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Hai bạn chưa là bạn bè");
        }
        Friendship f = friendshipRepository.findBetween(me, otherId)
                .filter(x -> x.getStatus() == FriendshipStatus.ACCEPTED)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Hai bạn chưa là bạn bè"));
        friendshipRepository.delete(f);
    }

    // ---------- lists ----------

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> friends(Long me, int page, int size) {
        Page<Friendship> p = friendshipRepository.findFriends(me, FriendshipStatus.ACCEPTED,
                List.of(-1L), PageRequest.of(page, size));
        return userCards.toPage(p, f -> other(f, me), Friendship::getAcceptedAt);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> incoming(Long me, int page, int size) {
        Page<Friendship> p = friendshipRepository.findActiveIncoming(
                me, FriendshipStatus.PENDING, PageRequest.of(page, size));
        return userCards.toPage(p, Friendship::getSenderId, Friendship::getCreatedAt);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> outgoing(Long me, int page, int size) {
        Page<Friendship> p = friendshipRepository.findActiveOutgoing(
                me, FriendshipStatus.PENDING, PageRequest.of(page, size));
        return userCards.toPage(p, Friendship::getReceiverId, Friendship::getCreatedAt);
    }

    // ---------- helpers ----------

    private void acceptInternal(Friendship f) {
        f.setStatus(FriendshipStatus.ACCEPTED);
        f.setAcceptedAt(LocalDateTime.now());
        // Friends now: a message request between them moves to the normal inbox
        conversationMemberRepository.clearRequests(Math.min(f.getSenderId(), f.getReceiverId()) + "_"
                + Math.max(f.getSenderId(), f.getReceiverId()));
        notificationService.notify(f.getSenderId(), f.getReceiverId(), NotificationType.FRIEND_ACCEPTED,
                "USER", f.getReceiverId(), "đã chấp nhận lời mời kết bạn của bạn");
    }

    private Friendship pending(Long senderId, Long receiverId) {
        return friendshipRepository
                .findBySenderIdAndReceiverIdAndStatus(senderId, receiverId, FriendshipStatus.PENDING)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND,
                        "Lời mời không tồn tại hoặc đã được xử lý"));
    }

    private Long other(Friendship f, Long me) {
        return f.getSenderId().equals(me) ? f.getReceiverId() : f.getSenderId();
    }
}