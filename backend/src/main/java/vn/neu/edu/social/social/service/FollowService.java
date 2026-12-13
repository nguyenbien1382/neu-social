package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.entity.FollowId;
import vn.neu.edu.social.social.repository.FollowRepository;
import vn.neu.edu.social.social.repository.FriendshipRepository;

@Service
@RequiredArgsConstructor
public class FollowService {

    private final FollowRepository followRepository;
    private final FriendshipRepository friendshipRepository;
    private final SocialGuard socialGuard;
    private final NotificationService notificationService;

    @Transactional
    public void follow(Long me, Long targetId) {
        socialGuard.requireReachable(me, targetId);
        friendshipRepository.lockPair(Math.min(me, targetId), Math.max(me, targetId));
        socialGuard.requireReachable(me, targetId);
        if (followRepository.insertIgnore(me, targetId) == 0) {
            return;                                  // already following: nothing to do
        }
        notificationService.notify(targetId, me, NotificationType.FOLLOW,
                "USER", me, "đã bắt đầu theo dõi bạn");
    }

    @Transactional
    public void unfollow(Long me, Long targetId) {
        if (followRepository.deleteIfExists(new FollowId(me, targetId)) > 0) {
            notificationService.removeFollow(targetId, me);
        }
    }
}
