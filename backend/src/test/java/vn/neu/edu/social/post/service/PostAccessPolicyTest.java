package vn.neu.edu.social.post.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostVisibility;
import vn.neu.edu.social.social.service.SocialGuard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** UC03: who may see a post. */
@ExtendWith(MockitoExtension.class)
class PostAccessPolicyTest {

    private static final Long AUTHOR = 2L;

    private final AuthUser viewer = new AuthUser(1L, "sv01@st.neu.edu.vn", AccountRole.USER);
    private final AuthUser author = new AuthUser(AUTHOR, "sv02@st.neu.edu.vn", AccountRole.USER);
    private final AuthUser admin = new AuthUser(99L, "admin@neusocial.local", AccountRole.ADMIN);

    @Mock SocialGuard socialGuard;
    @Mock GroupAccessChecker groupAccessChecker;
    @InjectMocks PostAccessPolicy policy;

    private Post post(PostVisibility visibility, PostStatus status) {
        Post p = new Post();
        p.setAuthorId(AUTHOR);
        p.setVisibility(visibility);
        p.setStatus(status);
        return p;
    }

    @Test
    void deletedPost_isGoneForEveryone_includingAdmin() {
        assertFalse(policy.canView(admin, post(PostVisibility.PUBLIC, PostStatus.DELETED)));
    }

    @Test
    void hiddenPost_isSeenOnlyByAuthorAndAdmin() {
        Post p = post(PostVisibility.PUBLIC, PostStatus.HIDDEN);

        assertFalse(policy.canView(viewer, p));
        assertTrue(policy.canView(author, p));
        assertTrue(policy.canView(admin, p));
    }

    @Test
    void publicPost_isVisibleToOtherUsers() {
        when(socialGuard.isActive(AUTHOR)).thenReturn(true);

        assertTrue(policy.canView(viewer, post(PostVisibility.PUBLIC, PostStatus.VISIBLE)));
    }

    @Test
    void postOfLockedAuthor_isHidden() {
        when(socialGuard.isActive(AUTHOR)).thenReturn(false);

        assertFalse(policy.canView(viewer, post(PostVisibility.PUBLIC, PostStatus.VISIBLE)));
    }

    @Test
    void blockedViewer_cannotSeeEvenAPublicPost() {
        when(socialGuard.isActive(AUTHOR)).thenReturn(true);
        when(socialGuard.isBlocked(viewer.id(), AUTHOR)).thenReturn(true);

        assertFalse(policy.canView(viewer, post(PostVisibility.PUBLIC, PostStatus.VISIBLE)));
    }

    @Test
    void friendsOnlyPost_needsAFriendship() {
        when(socialGuard.isActive(AUTHOR)).thenReturn(true);
        when(socialGuard.areFriends(viewer.id(), AUTHOR)).thenReturn(false, true);
        Post p = post(PostVisibility.FRIENDS, PostStatus.VISIBLE);

        assertFalse(policy.canView(viewer, p));    // not friends yet
        assertTrue(policy.canView(viewer, p));     // friends now
    }

    @Test
    void onlyMePost_isVisibleToAuthorOnly() {
        when(socialGuard.isActive(AUTHOR)).thenReturn(true);
        Post p = post(PostVisibility.ONLY_ME, PostStatus.VISIBLE);

        assertFalse(policy.canView(viewer, p));
        assertTrue(policy.canView(author, p));
    }

    @Test
    void groupPost_followsTheGroupRule_notThePostVisibility() {
        when(groupAccessChecker.canViewGroupContent(viewer.id(), 7L)).thenReturn(false);
        Post p = post(PostVisibility.PUBLIC, PostStatus.VISIBLE);
        p.setGroupId(7L);

        assertFalse(policy.canView(viewer, p));
    }

    @Test
    void kickedAuthor_cannotViewOwnPostInPrivateOrClosedGroup() {
        when(groupAccessChecker.canViewGroupContent(AUTHOR, 7L)).thenReturn(false);
        Post p = post(PostVisibility.PUBLIC, PostStatus.VISIBLE);
        p.setGroupId(7L);

        assertFalse(policy.canView(author, p));
    }

    @Test
    void deletedGroupPost_isGoneForEveryone_includingAdmin() {
        when(groupAccessChecker.isDeletedGroup(7L)).thenReturn(true);
        Post p = post(PostVisibility.PUBLIC, PostStatus.VISIBLE);
        p.setGroupId(7L);

        assertFalse(policy.canView(admin, p));
        assertFalse(policy.canView(author, p));
    }

    @Test
    void lockedAuthorPost_isNotShareable() {
        when(socialGuard.isActive(AUTHOR)).thenReturn(false);
        Post p = post(PostVisibility.PUBLIC, PostStatus.VISIBLE);

        assertFalse(policy.isShareable(p));
    }
}
