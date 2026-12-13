package vn.neu.edu.social.interaction.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.interaction.dto.ShareRequest;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.entity.PostVisibility;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostAssembler;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.post.service.PostTextService;
import vn.neu.edu.social.social.service.SocialGuard;

@Service
@RequiredArgsConstructor
public class ShareService {

    private final PostRepository postRepository;
    private final PostLookup postLookup;
    private final PostAccessPolicy accessPolicy;
    private final PostAssembler assembler;
    private final SocialGuard socialGuard;
    private final GroupAccessChecker groupAccessChecker;
    private final NotificationService notificationService;
    private final PostTextService textService;

    @Transactional
    public PostResponse share(AuthUser me, Long postId, ShareRequest req) {
        socialGuard.requireActive(me.id());
        Post target = postLookup.requireInteractable(me, postId);

        // Sharing a share shares the original (decision 7)
        Post original = (target.getPostType() == PostType.SHARE)
                ? postRepository.findById(target.getOriginalPostId())
                        .filter(o -> accessPolicy.canView(me, o))
                        .orElseThrow(() -> bad("Bài viết gốc không còn khả dụng"))
                : target;

        // UC08 step 5: check sharing permission and the original's status
        if (!accessPolicy.isShareable(original)) {
            throw bad("Bài viết này không cho phép chia sẻ");
        }
        if (req.groupId() != null && !groupAccessChecker.canPostInGroup(me.id(), req.groupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không thể chia sẻ vào nhóm này");
        }

        // UC08 step 6: the share record linked to the original
        Post share = new Post();
        share.setAuthorId(me.id());
        share.setPostType(PostType.SHARE);
        share.setOriginalPostId(original.getId());
        share.setContent(req.content() == null || req.content().isBlank() ? null : req.content().trim());
        // A share inside a group is public, like any group post (decision 4)
        share.setVisibility(req.groupId() != null ? PostVisibility.PUBLIC : req.visibility());
        share.setGroupId(req.groupId());
        postRepository.save(share);
        textService.afterPostSaved(me, share, null);          // hashtags and @mentions in the message

        // UC08 step 8. Links to the original, which its author can still see (never notify across a block
        // or to a locked/kicked author who can no longer view the original)
        if (!socialGuard.isBlocked(me.id(), original.getAuthorId())
                && socialGuard.isActive(original.getAuthorId())
                && accessPolicy.canView(new AuthUser(original.getAuthorId(), null, AccountRole.USER), original)) {
            notificationService.notify(original.getAuthorId(), me.id(), NotificationType.SHARE,
                    "POST", original.getId(), "đã chia sẻ bài viết của bạn");
        }

        return assembler.toResponse(share, me);
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
