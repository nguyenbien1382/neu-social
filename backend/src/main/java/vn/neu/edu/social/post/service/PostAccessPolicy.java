package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.entity.PostVisibility;
import vn.neu.edu.social.social.service.SocialGuard;

import java.util.EnumSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class PostAccessPolicy {

    private final SocialGuard socialGuard;
    private final GroupAccessChecker groupAccessChecker;

    public boolean canView(AuthUser viewer, Post post) {
        if (post.getStatus() == PostStatus.DELETED) return false;
        if (post.getGroupId() != null && groupAccessChecker.isDeletedGroup(post.getGroupId())) return false;
        if (viewer.role() == AccountRole.ADMIN) return true;

        boolean author = viewer.id().equals(post.getAuthorId());
        if (post.getStatus() == PostStatus.HIDDEN) {
            return author && (post.getGroupId() == null
                    || groupAccessChecker.canViewGroupContent(viewer.id(), post.getGroupId()));
        }
        if (post.getGroupId() != null) {
            if (!groupAccessChecker.canViewGroupContent(viewer.id(), post.getGroupId())) return false;
            if (author) return true;
            if (!socialGuard.isActive(post.getAuthorId())) return false;
            // Not for anonymous posts: "not found" after a block would reveal who wrote it
            return post.isAnonymous() || !socialGuard.isBlocked(viewer.id(), post.getAuthorId());
        }
        if (author) return true;

        if (!socialGuard.isActive(post.getAuthorId())) return false;
        if (socialGuard.isBlocked(viewer.id(), post.getAuthorId())) return false;

        return switch (post.getVisibility()) {
            case PUBLIC -> true;
            case FRIENDS -> socialGuard.areFriends(viewer.id(), post.getAuthorId());
            case ONLY_ME -> false;
        };
    }

    /**
     * UC08 "bài viết cho phép chia sẻ": visible, not itself a share, and either a PUBLIC post
     * on a profile or a post inside a PUBLIC group (decision 7).
     */
    public boolean isShareable(Post post) {
        if (post.getStatus() != PostStatus.VISIBLE || post.getPostType() == PostType.SHARE) {
            return false;
        }
        if (!socialGuard.isActive(post.getAuthorId())) {
            return false;
        }
        return post.getGroupId() == null
                ? post.getVisibility() == PostVisibility.PUBLIC
                : groupAccessChecker.isPublicGroup(post.getGroupId());
    }

    /** Which visibilities may the viewer see on this author's profile? */
    public Set<PostVisibility> visibleOnProfile(AuthUser viewer, Long authorId) {
        if (viewer.id().equals(authorId) || viewer.role() == AccountRole.ADMIN) {
            return EnumSet.allOf(PostVisibility.class);
        }
        return socialGuard.areFriends(viewer.id(), authorId)
                ? EnumSet.of(PostVisibility.PUBLIC, PostVisibility.FRIENDS)
                : EnumSet.of(PostVisibility.PUBLIC);
    }
}