package vn.neu.edu.social.interaction.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.interaction.dto.LikeResponse;
import vn.neu.edu.social.interaction.entity.PostLike;
import vn.neu.edu.social.interaction.entity.PostLikeId;
import vn.neu.edu.social.interaction.repository.PostLikeRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

@Service
@RequiredArgsConstructor
public class LikeService {

    private final PostLikeRepository likeRepository;
    private final PostLookup postLookup;
    private final SocialGuard socialGuard;
    private final NotificationService notificationService;
    private final UserCardMapper userCards;

    @Transactional
    public LikeResponse like(AuthUser me, Long postId) {
        socialGuard.requireActive(me.id());
        Post post = postLookup.requireViewable(me, postId);

        PostLikeId id = new PostLikeId(postId, me.id());
        if (!likeRepository.existsById(id)) {
            likeRepository.save(new PostLike(id));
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
        if (likeRepository.existsById(id)) {
            likeRepository.deleteById(id);
            notificationService.remove(post.getAuthorId(), me.id(), NotificationType.LIKE, "POST", postId);
        }
        return new LikeResponse(false, likeRepository.countByIdPostId(postId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> likers(AuthUser me, Long postId, int page, int size) {
        postLookup.requireViewable(me, postId);
        Page<PostLike> p = likeRepository.findByIdPostIdOrderByCreatedAtDesc(postId, PageRequest.of(page, size));
        return userCards.toPage(p, l -> l.getId().getAccountId(), PostLike::getCreatedAt);
    }
}
