package vn.neu.edu.social.interaction.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.interaction.dto.LikeResponse;
import vn.neu.edu.social.interaction.entity.PostLike;
import vn.neu.edu.social.interaction.entity.PostLikeId;
import vn.neu.edu.social.interaction.repository.PostLikeRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LikeService {

    private final PostLikeRepository likeRepository;
    private final PostLookup postLookup;
    private final PostAccessPolicy postAccessPolicy;
    private final SocialGuard socialGuard;
    private final GroupAccessChecker groupAccessChecker;
    private final BlockRepository blockRepository;
    private final NotificationService notificationService;
    private final UserCardMapper userCards;

    @Transactional
    public LikeResponse like(AuthUser me, Long postId) {
        socialGuard.requireActive(me.id());
        Post post = postLookup.requireInteractable(me, postId);
        if (post.getGroupId() != null && !groupAccessChecker.canPostInGroup(me.id(), post.getGroupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để thích bài viết");
        }

        if (likeRepository.insertIgnore(postId, me.id()) > 0
                && !socialGuard.isBlocked(me.id(), post.getAuthorId())
                && socialGuard.isActive(post.getAuthorId())
                && postAccessPolicy.canView(new AuthUser(post.getAuthorId(), null, AccountRole.USER), post)) {
            // notify() skips self-notifications (UC06: "nếu người tương tác không phải chủ bài viết")
            notificationService.notify(post.getAuthorId(), me.id(), NotificationType.LIKE,
                    "POST", postId, "đã thích bài viết của bạn");
        }
        return new LikeResponse(true, likeRepository.countByIdPostId(postId));
    }

    @Transactional
    public LikeResponse unlike(AuthUser me, Long postId) {
        Post post = postLookup.requireViewable(me, postId);

        PostLikeId id = new PostLikeId(postId, me.id());
        if (likeRepository.deleteIfExists(id) > 0) {
            notificationService.remove(post.getAuthorId(), me.id(), NotificationType.LIKE, "POST", postId);
        }
        return new LikeResponse(false, likeRepository.countByIdPostId(postId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> likers(AuthUser me, Long postId, int page, int size) {
        postLookup.requireViewable(me, postId);
        List<Long> blocked = blockRepository.findIdsBlockedWith(me.id());
        List<Long> excluded = blocked.isEmpty() ? List.of(-1L) : blocked;
        Page<PostLike> p = likeRepository.findActiveLikers(postId, excluded, PageRequest.of(page, size));
        return userCards.toPage(p, l -> l.getId().getAccountId(), PostLike::getCreatedAt);
    }
}
