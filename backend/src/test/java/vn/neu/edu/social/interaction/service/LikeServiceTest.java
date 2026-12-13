package vn.neu.edu.social.interaction.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.interaction.dto.LikeResponse;
import vn.neu.edu.social.interaction.repository.PostLikeRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** UC06: liking a post. */
@ExtendWith(MockitoExtension.class)
class LikeServiceTest {

    private static final Long POST_ID = 10L;
    private static final Long AUTHOR = 2L;

    private final AuthUser me = new AuthUser(1L, "sv01@st.neu.edu.vn", AccountRole.USER);

    @Mock PostLikeRepository likeRepository;
    @Mock PostLookup postLookup;
    @Mock PostAccessPolicy postAccessPolicy;
    @Mock SocialGuard socialGuard;
    @Mock GroupAccessChecker groupAccessChecker;
    @Mock BlockRepository blockRepository;
    @Mock NotificationService notificationService;
    @Mock UserCardMapper userCards;
    @InjectMocks LikeService service;

    private Post interactablePost() {
        Post p = new Post();
        p.setAuthorId(AUTHOR);
        when(postLookup.requireInteractable(me, POST_ID)).thenReturn(p);
        return p;
    }

    private Post viewablePost() {
        Post p = new Post();
        p.setAuthorId(AUTHOR);
        when(postLookup.requireViewable(me, POST_ID)).thenReturn(p);
        return p;
    }

    @Test
    void like_firstTime_savesTheLikeAndNotifiesTheAuthor() {
        Post p = interactablePost();
        when(likeRepository.insertIgnore(POST_ID, me.id())).thenReturn(1);
        when(likeRepository.countByIdPostId(POST_ID)).thenReturn(1L);
        when(socialGuard.isActive(AUTHOR)).thenReturn(true);
        when(postAccessPolicy.canView(any(), eq(p))).thenReturn(true);

        LikeResponse result = service.like(me, POST_ID);

        verify(likeRepository).insertIgnore(POST_ID, me.id());
        verify(notificationService).notify(eq(AUTHOR), eq(me.id()), eq(NotificationType.LIKE),
                eq("POST"), eq(POST_ID), anyString());
        assertTrue(result.liked());
        assertEquals(1L, result.likeCount());
    }

    @Test
    void like_again_changesNothing() {
        interactablePost();
        when(likeRepository.insertIgnore(POST_ID, me.id())).thenReturn(0);
        when(likeRepository.countByIdPostId(POST_ID)).thenReturn(1L);

        LikeResponse result = service.like(me, POST_ID);

        verifyNoInteractions(notificationService);
        assertTrue(result.liked());
    }

    @Test
    void unlike_whenNotLiked_changesNothing() {
        viewablePost();
        when(likeRepository.deleteIfExists(any())).thenReturn(0);

        LikeResponse result = service.unlike(me, POST_ID);

        verifyNoInteractions(notificationService);
        assertFalse(result.liked());
    }

    @Test
    void like_onAPostICannotSee_fails() {
        when(postLookup.requireInteractable(me, POST_ID))
                .thenThrow(new AppException(HttpStatus.NOT_FOUND, "Bài viết không tồn tại"));

        assertThrows(AppException.class, () -> service.like(me, POST_ID));

        verifyNoInteractions(likeRepository);
    }
}
