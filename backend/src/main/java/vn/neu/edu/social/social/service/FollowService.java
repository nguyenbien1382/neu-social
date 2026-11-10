package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.entity.Follow;
import vn.neu.edu.social.social.entity.FollowId;
import vn.neu.edu.social.social.repository.FollowRepository;

@Service
@RequiredArgsConstructor
public class FollowService {

    private final FollowRepository followRepository;
    private final SocialGuard socialGuard;
    private final NotificationService notificationService;

    @Transactional
    public void follow(Long me, Long targetId) {
        socialGuard.requireReachable(me, targetId);
        FollowId id = new FollowId(me, targetId);
        if (followRepository.existsById(id)) {
            return;                                  // already following: nothing to do
        }
        followRepository.save(new Follow(id));
        notificationService.notify(targetId, me, NotificationType.FOLLOW,
                "USER", me, "đã bắt đầu theo dõi bạn");
    }

    @Transactional
    public void unfollow(Long me, Long targetId) {
        followRepository.deleteById(new FollowId(me, targetId));   // no error if it doesn't exist
    }
}