package vn.neu.edu.social.report.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.repository.MessageHiddenRepository;
import vn.neu.edu.social.chat.service.ChatAccess;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.report.dto.ReportRequest;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.dto.ReportedContentResponse;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportReason;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;
import vn.neu.edu.social.report.repository.ReportRepository;
import vn.neu.edu.social.social.service.SocialGuard;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    private final AuthUser me = new AuthUser(1L, "u1@st.neu.edu.vn", AccountRole.USER);

    @Mock ReportRepository reportRepository;
    @Mock ReportTargetResolver resolver;
    @Mock SocialGuard socialGuard;
    @Mock PostRepository postRepository;
    @Mock PostAccessPolicy postAccessPolicy;
    @Mock CommentRepository commentRepository;
    @Mock StudyGroupRepository groupRepository;
    @Mock AccountRepository accountRepository;
    @Mock ChatAccess chatAccess;
    @Mock MessageHiddenRepository messageHiddenRepository;
    @InjectMocks ReportService service;

    @Test
    void create_recalledMessage_isNotFound() {
        Message m = new Message();
        m.setId(50L);
        m.setRecalledAt(LocalDateTime.now());
        when(chatAccess.requireMessage(50L, 1L)).thenReturn(m);

        AppException e = assertThrows(AppException.class,
                () -> service.create(me, new ReportRequest(ReportTargetType.MESSAGE, 50L, ReportReason.HARASSMENT, null)));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void create_blockedUsersComment_isNotFound() {
        Comment c = new Comment();
        c.setId(20L);
        c.setPostId(10L);
        c.setAuthorId(2L);
        c.setStatus(CommentStatus.VISIBLE);
        when(commentRepository.findById(20L)).thenReturn(Optional.of(c));
        when(socialGuard.isActive(2L)).thenReturn(true);
        when(socialGuard.isBlocked(1L, 2L)).thenReturn(true);

        AppException e = assertThrows(AppException.class,
                () -> service.create(me, new ReportRequest(ReportTargetType.COMMENT, 20L, ReportReason.SPAM, null)));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void create_commentOnInaccessiblePost_usesUniformNotFoundMessage() {
        Comment c = new Comment();
        c.setId(20L);
        c.setPostId(10L);
        c.setAuthorId(2L);
        c.setStatus(CommentStatus.VISIBLE);
        Post privatePost = new Post();
        privatePost.setId(10L);
        privatePost.setStatus(PostStatus.VISIBLE);
        when(commentRepository.findById(20L)).thenReturn(Optional.of(c));
        when(socialGuard.isActive(2L)).thenReturn(true);
        when(socialGuard.isBlocked(1L, 2L)).thenReturn(false);
        when(postRepository.findById(10L)).thenReturn(Optional.of(privatePost));
        when(postAccessPolicy.canView(me, privatePost)).thenReturn(false);

        AppException e = assertThrows(AppException.class,
                () -> service.create(me, new ReportRequest(ReportTargetType.COMMENT, 20L, ReportReason.SPAM, null)));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        assertEquals("Nội dung bị báo cáo không tồn tại", e.getMessage());
    }

    @Test
    void create_hiddenPost_isNotFound() {
        Post hidden = new Post();
        hidden.setId(10L);
        hidden.setStatus(PostStatus.HIDDEN);
        when(postRepository.findById(10L)).thenReturn(Optional.of(hidden));

        AppException e = assertThrows(AppException.class,
                () -> service.create(me, new ReportRequest(ReportTargetType.POST, 10L, ReportReason.SPAM, null)));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    @Test
    void create_storesImmutablePreviewSnapshot_andReportedContentReturnsIt() {
        Post post = new Post();
        post.setId(10L);
        post.setStatus(PostStatus.VISIBLE);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(postAccessPolicy.canView(me, post)).thenReturn(true);
        when(resolver.resolve(ReportTargetType.POST, 10L))
                .thenReturn(Optional.of(new ReportTarget(ReportTargetType.POST, 10L, 2L, "original spam", "VISIBLE", 10L)));
        when(reportRepository.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
                1L, ReportTargetType.POST, 10L, ReportStatus.PENDING)).thenReturn(false);

        service.create(me, new ReportRequest(ReportTargetType.POST, 10L, ReportReason.SPAM, null));

        ArgumentCaptor<Report> cap = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(cap.capture());
        Report saved = cap.getValue();
        saved.setId(99L);
        assertEquals("original spam", saved.getTargetPreview());

        // Later, author edits post to private sensitive text — reporter still only sees the snapshot
        when(reportRepository.findById(99L)).thenReturn(Optional.of(saved));
        when(resolver.resolve(ReportTargetType.POST, 10L))
                .thenReturn(Optional.of(new ReportTarget(ReportTargetType.POST, 10L, 2L, "edited secret", "VISIBLE", 10L)));

        ReportedContentResponse resp = service.reportedContent(me, 99L);
        assertEquals("original spam", resp.preview());
    }
}
