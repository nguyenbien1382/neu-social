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
import vn.neu.edu.social.file.repository.StoredFileRepository;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.interaction.dto.CommentRequest;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC06: who may delete a comment, and which notification a reply sends. */
@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    private static final Long POST_AUTHOR = 1L;
    private static final Long COMMENTER = 2L;
    private static final Long GROUP_OWNER = 3L;
    private static final Long REPLIER = 4L;
    private static final Long GROUP = 50L;
    private static final Long POST = 100L;
    private static final Long COMMENT = 200L;

    @Mock CommentRepository commentRepository;
    @Mock BlockRepository blockRepository;
    @Mock PostRepository postRepository;
    @Mock PostLookup postLookup;
    @Mock PostAccessPolicy postAccessPolicy;
    @Mock SocialGuard socialGuard;
    @Mock UserCardMapper userCards;
    @Mock NotificationService notificationService;
    @Mock FileStorageService fileStorageService;
    @Mock StoredFileRepository fileRepository;
    @Mock GroupAccessChecker groupAccessChecker;
    @Mock vn.neu.edu.social.interaction.repository.CommentLikeRepository commentLikeRepository;
    @Mock vn.neu.edu.social.post.service.PostTextService textService;
    @InjectMocks CommentService service;

    private static AuthUser user(Long id) {
        return new AuthUser(id, "u" + id + "@neu.edu.vn", AccountRole.USER);
    }

    private static Post post(Long groupId) {
        Post p = new Post();
        p.setId(POST);
        p.setAuthorId(POST_AUTHOR);
        p.setGroupId(groupId);
        return p;
    }

    private static Comment comment() {
        Comment c = new Comment();
        c.setId(COMMENT);
        c.setPostId(POST);
        c.setAuthorId(COMMENTER);
        return c;
    }

    @Test
    void delete_byTheGroupOwner_isAllowed() {
        Comment c = comment();
        when(commentRepository.findPostIdById(COMMENT)).thenReturn(Optional.of(POST));
        when(commentRepository.findById(COMMENT)).thenReturn(Optional.of(c));
        when(commentRepository.findDescendantIds(COMMENT)).thenReturn(List.of(201L));
        when(postRepository.findById(POST)).thenReturn(Optional.of(post(GROUP)));
        when(groupAccessChecker.isModerator(GROUP_OWNER, GROUP)).thenReturn(true);

        service.delete(user(GROUP_OWNER), COMMENT);

        assertEquals(CommentStatus.DELETED, c.getStatus());
        verify(commentRepository).updateStatusOfDescendants(COMMENT, CommentStatus.DELETED);
        verify(notificationService).forgetTargets(eq("COMMENT"), eq(List.of(COMMENT, 201L)));
    }

    @Test
    void delete_bySomeoneElse_isForbidden() {
        Post p = post(GROUP);
        when(commentRepository.findPostIdById(COMMENT)).thenReturn(Optional.of(POST));
        when(commentRepository.findById(COMMENT)).thenReturn(Optional.of(comment()));
        when(postRepository.findById(POST)).thenReturn(Optional.of(p));
        when(groupAccessChecker.isModerator(REPLIER, GROUP)).thenReturn(false);
        when(postAccessPolicy.canView(any(), eq(p))).thenReturn(true);

        AppException e = assertThrows(AppException.class, () -> service.delete(user(REPLIER), COMMENT));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void delete_byKickedPostAuthorInPublicGroup_isForbidden() {
        Post p = post(GROUP);
        when(commentRepository.findPostIdById(COMMENT)).thenReturn(Optional.of(POST));
        when(commentRepository.findById(COMMENT)).thenReturn(Optional.of(comment()));
        when(postRepository.findById(POST)).thenReturn(Optional.of(p));
        when(groupAccessChecker.isModerator(POST_AUTHOR, GROUP)).thenReturn(false);
        when(groupAccessChecker.canPostInGroup(POST_AUTHOR, GROUP)).thenReturn(false);
        when(postAccessPolicy.canView(any(), eq(p))).thenReturn(true);

        AppException e = assertThrows(AppException.class, () -> service.delete(user(POST_AUTHOR), COMMENT));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void delete_onAdminHiddenPost_byAuthor_isForbidden() {
        Post hidden = post(null);
        hidden.setStatus(PostStatus.HIDDEN);
        when(commentRepository.findPostIdById(COMMENT)).thenReturn(Optional.of(POST));
        when(commentRepository.findById(COMMENT)).thenReturn(Optional.of(comment()));
        when(postRepository.findById(POST)).thenReturn(Optional.of(hidden));
        when(postAccessPolicy.canView(any(), eq(hidden))).thenReturn(true);

        AppException e = assertThrows(AppException.class, () -> service.delete(user(POST_AUTHOR), COMMENT));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }

    @Test
    void reply_notifiesTheCommenterWithReplyAndThePostAuthorWithComment() {
        Post p = post(null);
        when(postLookup.requireInteractable(any(), eq(POST))).thenReturn(p);
        when(commentRepository.findById(COMMENT)).thenReturn(Optional.of(comment()));
        when(socialGuard.isActive(COMMENTER)).thenReturn(true);
        when(socialGuard.isActive(POST_AUTHOR)).thenReturn(true);
        when(postAccessPolicy.canView(any(), eq(p))).thenReturn(true);
        when(userCards.load(anyCollection())).thenReturn(Map.of(REPLIER, new UserCard(REPLIER, "Replier", null)));
        when(fileRepository.findAllById(anyCollection())).thenReturn(List.of());
        when(commentRepository.save(any())).thenAnswer(inv -> {     // the database would assign the id
            Comment saved = inv.getArgument(0);
            saved.setId(COMMENT + 1);
            return saved;
        });

        service.create(user(REPLIER), POST, new CommentRequest("Đồng ý", COMMENT, false, null));

        verify(notificationService).notify(eq(COMMENTER), eq(REPLIER), eq(NotificationType.REPLY),
                eq("POST"), eq(POST), startsWith("đã trả lời"), startsWith("đã trả lời"));
        // Several comments on one post group into "A và N người khác đã bình luận về bài viết của bạn"
        verify(notificationService).notify(eq(POST_AUTHOR), eq(REPLIER), eq(NotificationType.COMMENT),
                eq("POST"), eq(POST), startsWith("đã bình luận"), eq("đã bình luận về bài viết của bạn"));
    }

    @Test
    void reply_inPrivateGroup_doesNotNotifyKickedPostAuthor() {
        Post p = post(GROUP);
        when(postLookup.requireInteractable(any(), eq(POST))).thenReturn(p);
        when(groupAccessChecker.canPostInGroup(REPLIER, GROUP)).thenReturn(true);
        when(socialGuard.isActive(POST_AUTHOR)).thenReturn(true);
        when(postAccessPolicy.canView(any(), eq(p))).thenReturn(false);
        when(userCards.load(anyCollection())).thenReturn(Map.of(REPLIER, new UserCard(REPLIER, "Replier", null)));
        when(fileRepository.findAllById(anyCollection())).thenReturn(List.of());
        when(commentRepository.save(any())).thenAnswer(inv -> {
            Comment saved = inv.getArgument(0);
            saved.setId(COMMENT + 1);
            return saved;
        });

        service.create(user(REPLIER), POST, new CommentRequest("Secret group discussion", null, false, null));

        verify(notificationService, never()).notify(eq(POST_AUTHOR), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_replyToLevel3WithBlockedLevel2Parent_isRejected() {
        Post p = post(null);
        Comment level2 = new Comment();
        level2.setId(201L);
        level2.setPostId(POST);
        level2.setParentId(COMMENT);
        level2.setAuthorId(99L);
        Comment level3 = new Comment();
        level3.setId(202L);
        level3.setPostId(POST);
        level3.setParentId(201L);
        level3.setAuthorId(COMMENTER);

        when(postLookup.requireInteractable(any(), eq(POST))).thenReturn(p);
        when(commentRepository.findById(202L)).thenReturn(Optional.of(level3));
        when(commentRepository.findById(201L)).thenReturn(Optional.of(level2));
        when(socialGuard.isActive(COMMENTER)).thenReturn(true);
        when(socialGuard.isActive(99L)).thenReturn(true);
        when(socialGuard.isBlocked(REPLIER, COMMENTER)).thenReturn(false);
        when(socialGuard.isBlocked(REPLIER, 99L)).thenReturn(true);

        AppException e = assertThrows(AppException.class,
                () -> service.create(user(REPLIER), POST, new CommentRequest("Sneak reply", 202L, false, null)));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
    }

    @Test
    void unlike_onHiddenComment_isNotFound() {
        Comment hidden = comment();
        hidden.setStatus(CommentStatus.HIDDEN);
        when(commentRepository.findById(COMMENT)).thenReturn(Optional.of(hidden));

        AppException e = assertThrows(AppException.class, () -> service.unlike(user(REPLIER), COMMENT));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void create_inGroupByNonMember_isForbidden() {
        when(postLookup.requireInteractable(any(), eq(POST))).thenReturn(post(GROUP));
        when(groupAccessChecker.canPostInGroup(REPLIER, GROUP)).thenReturn(false);

        AppException e = assertThrows(AppException.class,
                () -> service.create(user(REPLIER), POST, new CommentRequest("Hi", null, false, null)));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
    }
}
