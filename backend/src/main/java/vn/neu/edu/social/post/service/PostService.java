package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.file.dto.FileResponse;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.post.dto.ProfilePhoto;
import vn.neu.edu.social.post.dto.ProfilePhotoRow;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.PostLike;
import vn.neu.edu.social.interaction.entity.PostLikeId;
import vn.neu.edu.social.interaction.entity.SavedPost;
import vn.neu.edu.social.interaction.entity.SavedPostId;
import vn.neu.edu.social.interaction.repository.PostLikeRepository;
import vn.neu.edu.social.interaction.repository.SavedPostRepository;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.dto.PostRequest;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.entity.PostVisibility;
import vn.neu.edu.social.post.entity.Tag;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.repository.TagRepository;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.SocialGuard;

import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.post.dto.PollRequest;
import vn.neu.edu.social.post.entity.Poll;
import vn.neu.edu.social.post.entity.PollOption;
import vn.neu.edu.social.post.entity.PollVote;
import vn.neu.edu.social.post.repository.PollOptionRepository;
import vn.neu.edu.social.post.repository.PollRepository;
import vn.neu.edu.social.post.repository.PollVoteRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository postRepository;
    private final CourseRepository courseRepository;
    private final TagRepository tagRepository;
    private final FileStorageService fileStorageService;
    private final PostAccessPolicy accessPolicy;
    private final PostAssembler assembler;
    private final SocialGuard socialGuard;
    private final PostLookup postLookup;
    private final GroupAccessChecker groupAccessChecker;
    private final StudyGroupRepository groupRepository;
    private final BlockRepository blockRepository;
    private final SavedPostRepository savedPostRepository;
    private final PostLikeRepository likeRepository;
    private final NotificationService notificationService;
    private final PostTextService textService;
    private final CommentRepository commentRepository;
    private final PollRepository pollRepository;
    private final PollOptionRepository pollOptionRepository;
    private final PollVoteRepository pollVoteRepository;

    // ---------- UC03 main flow: create ----------

    @Transactional
    public PostResponse create(AuthUser me, PostRequest req) {
        socialGuard.requireActive(me.id());
        if (req.anonymous()) {
            throw bad("Chỉ có thể đăng ẩn danh trong nhóm");
        }
        Post post = new Post();
        post.setAuthorId(me.id());
        apply(post, req, me.id());
        postRepository.save(post);
        createPoll(post, req.poll());
        textService.afterPostSaved(me, post, null);
        return assembler.toResponse(post, me);
    }

    // ---------- UC03 flow 3.1: edit ----------

    @Transactional
    public PostResponse update(AuthUser me, Long postId, PostRequest req) {
        Post post = requireOwnPost(me, postId);
        requireGroupWriteAccess(me, post);
        String oldContent = post.getContent();

        if (post.getPostType() == PostType.SHARE) {
            // UC08: a share only lets you change its message and visibility
            boolean extras = (req.tagIds() != null && !req.tagIds().isEmpty())
                    || (req.fileIds() != null && !req.fileIds().isEmpty())
                    || req.courseId() != null;
            if (req.postType() != PostType.SHARE || extras) {
                throw bad("Bài chia sẻ chỉ được sửa lời nhắn và phạm vi hiển thị");
            }
            post.setContent(req.content() == null || req.content().isBlank() ? null : req.content().trim());
            post.setVisibility(req.visibility());
        } else {
            apply(post, req, me.id());          // still rejects postType SHARE (Phase 4)
            if (post.getContent() == null && pollRepository.findByPostId(post.getId()).isPresent()) {
                throw bad("Bình chọn cần có câu hỏi trong nội dung bài viết");
            }
        }
        if (post.getGroupId() != null) {
            post.setVisibility(PostVisibility.PUBLIC);      // group posts are always public (decision 4)
        }
        if (post.getPostType() != PostType.QUESTION) {
            post.setAcceptedCommentId(null);                // no longer a question: no best answer
        }
        post.setUpdatedAt(LocalDateTime.now());
        textService.afterPostSaved(me, post, oldContent);
        return assembler.toResponse(post, me);
    }

    /** The author, or a moderator of the post's active group, may delete VISIBLE posts (decision 5). Soft delete. */
    @Transactional
    public void delete(AuthUser me, Long postId) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() != PostStatus.DELETED)
                .orElseThrow(this::notFound);
        if (post.getGroupId() != null && groupAccessChecker.isDeletedGroup(post.getGroupId())) {
            throw notFound();
        }
        boolean admin = me.role() == AccountRole.ADMIN;
        boolean author = post.getAuthorId().equals(me.id());
        boolean groupModerator = post.getGroupId() != null && groupAccessChecker.isModerator(me.id(), post.getGroupId());
        if (!author && !groupModerator && !admin) {
            if (!accessPolicy.canView(me, post)) {
                throw notFound();
            }
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền xóa bài viết này");
        }
        if (post.getStatus() == PostStatus.HIDDEN && !admin) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bài viết đã bị quản trị viên ẩn");
        }
        post.setStatus(PostStatus.DELETED);
        post.setPinnedAt(null);
        List<Long> commentIds = commentRepository.findIdsByPostId(postId);
        commentRepository.softDeleteByPostId(postId);
        notificationService.forgetTargets("POST", List.of(postId));
        notificationService.forgetTargets("COMMENT", commentIds);
    }

    // ---------- Q&A: the asker picks the best answer ----------

    @Transactional
    public PostResponse acceptAnswer(AuthUser me, Long postId, Long commentId) {
        Post post = requireOwnPost(me, postId);
        requireGroupWriteAccess(me, post);
        if (post.getPostType() != PostType.QUESTION) {
            throw bad("Chỉ có thể chọn câu trả lời cho bài viết dạng câu hỏi");
        }
        Comment answer = commentRepository.findById(commentId)
                .filter(c -> c.getPostId().equals(postId) && isCommentChainVisible(c, me.id()))
                .orElseThrow(() -> bad("Bình luận không tồn tại"));
        if (answer.getAuthorId().equals(me.id())) {
            throw bad("Không thể chọn bình luận của chính bạn");
        }
        Long previousId = post.getAcceptedCommentId();
        if (!commentId.equals(previousId)) {
            if (previousId != null) {
                removeAcceptedAnswerNotification(previousId, postId);
            }
            post.setAcceptedCommentId(commentId);
            // Never push notifications across a block or to users who can no longer view the post (e.g. kicked from private group)
            if (socialGuard.isActive(answer.getAuthorId())
                    && !socialGuard.isBlocked(me.id(), answer.getAuthorId())
                    && accessPolicy.canView(new AuthUser(answer.getAuthorId(), null, AccountRole.USER), post)) {
                if (post.isAnonymous()) {
                    notificationService.notify(answer.getAuthorId(), null, NotificationType.ANSWER_ACCEPTED, "POST", postId,
                            "Câu trả lời của bạn đã được chọn là câu trả lời hay nhất");
                } else {
                    notificationService.notify(answer.getAuthorId(), me.id(), NotificationType.ANSWER_ACCEPTED, "POST", postId,
                            "đã chọn câu trả lời của bạn là câu trả lời hay nhất");
                }
            }
        }
        return assembler.toResponse(post, me);
    }

    @Transactional
    public PostResponse clearAnswer(AuthUser me, Long postId) {
        Post post = requireOwnPost(me, postId);
        requireGroupWriteAccess(me, post);
        if (post.getAcceptedCommentId() != null) {
            removeAcceptedAnswerNotification(post.getAcceptedCommentId(), postId);
            post.setAcceptedCommentId(null);
        }
        return assembler.toResponse(post, me);
    }

    /** status: ALL, UNANSWERED (no comment yet), UNSOLVED (no best answer), SOLVED. */
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> questions(AuthUser me, String status, Long courseId, Long before, int size) {
        int state = switch (status == null ? "ALL" : status.toUpperCase()) {
            case "UNANSWERED" -> 1;
            case "UNSOLVED" -> 2;
            case "SOLVED" -> 3;
            default -> 0;
        };
        List<Post> rows = postRepository.findQuestions(me.id(), state, courseId == null ? -1 : courseId,
                cursor(before), size + 1);
        return toPage(rows, size, me);
    }

    // ---------- courses and hashtags ----------

    @Transactional(readOnly = true)
    public CursorPage<PostResponse> coursePosts(AuthUser me, Long courseId, Long before, int size) {
        return toPage(postRepository.findCoursePosts(me.id(), courseId, cursor(before), size + 1), size, me);
    }

    @Transactional(readOnly = true)
    public CursorPage<PostResponse> hashtagPosts(AuthUser me, String rawTag, Long before, int size) {
        String tag = TextEntities.normalizeTag(rawTag);
        if (tag == null) return new CursorPage<>(List.of(), null);
        return toPage(postRepository.findByHashtag(me.id(), tag, cursor(before), size + 1), size, me);
    }

    // ---------- group announcements ----------

    private static final int MAX_PINNED = 3;

    @Transactional
    public PostResponse pin(AuthUser me, Long postId, boolean pinned) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() == PostStatus.VISIBLE && p.getGroupId() != null)
                .orElseThrow(this::notFound);
        if (!accessPolicy.canView(me, post)) {
            throw notFound();
        }
        if (!groupAccessChecker.isModerator(me.id(), post.getGroupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ quản trị nhóm mới ghim được bài viết");
        }
        if (pinned && post.getPinnedAt() == null) {
            postRepository.lockGroupForPin(post.getGroupId());
            if (postRepository.countPinned(post.getGroupId(), PostStatus.VISIBLE) >= MAX_PINNED) {
                throw bad("Mỗi nhóm ghim tối đa " + MAX_PINNED + " bài viết, hãy bỏ ghim một bài trước");
            }
            post.setPinnedAt(LocalDateTime.now());
        } else if (!pinned) {
            post.setPinnedAt(null);
        }
        return assembler.toResponse(post, me);
    }

    @Transactional(readOnly = true)
    public List<PostResponse> pinnedPosts(AuthUser viewer, Long groupId) {
        requireGroupViewable(viewer, groupId);
        List<Post> rows = postRepository.findPinned(groupId, PostStatus.VISIBLE).stream()
                .filter(p -> accessPolicy.canView(viewer, p)).toList();
        return assembler.toResponses(rows, viewer);
    }

    // ---------- polls ----------

    private static final int MAX_POLL_DAYS = 365;

    private void createPoll(Post post, PollRequest req) {
        if (req == null) return;
        if (post.getContent() == null) {
            throw bad("Bình chọn cần có câu hỏi trong nội dung bài viết");
        }
        List<String> options = req.options().stream().map(String::trim).toList();
        if (options.stream().map(s -> s.toLowerCase(Locale.ROOT)).distinct().count() != options.size()) {
            throw bad("Các lựa chọn bình chọn không được trùng nhau");
        }
        if (req.closesAt() != null && (req.closesAt().isBefore(LocalDateTime.now().plusMinutes(5))
                || req.closesAt().isAfter(LocalDateTime.now().plusDays(MAX_POLL_DAYS)))) {
            throw bad("Thời gian kết thúc bình chọn không hợp lệ");
        }
        Poll poll = new Poll();
        poll.setPostId(post.getId());
        poll.setMultipleChoice(req.multipleChoice());
        poll.setClosesAt(req.closesAt());
        pollRepository.save(poll);
        for (int i = 0; i < options.size(); i++) {
            pollOptionRepository.save(new PollOption(poll.getId(), options.get(i), (short) i));
        }
    }

    /** Replaces my choice(s). An empty list takes my vote back. */
    @Transactional
    public PostResponse vote(AuthUser me, Long postId, List<Long> optionIds) {
        socialGuard.requireActive(me.id());
        Post post = postLookup.requireInteractable(me, postId);
        requireGroupWriteAccess(me, post);
        Poll poll = pollRepository.findByPostId(postId).orElseThrow(() -> bad("Bài viết không có bình chọn"));
        if (poll.isClosed()) {
            throw bad("Bình chọn đã kết thúc");
        }
        List<Long> chosen = optionIds == null ? List.of()
                : optionIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (!poll.isMultipleChoice() && chosen.size() > 1) {
            throw bad("Bình chọn này chỉ được chọn một phương án");
        }
        Set<Long> valid = pollRepository.findOptionsOf(poll.getId()).stream().map(PollOption::getId)
                .collect(Collectors.toSet());
        if (!valid.containsAll(chosen)) {
            throw bad("Phương án không hợp lệ");
        }
        // Serialize concurrent votes per (poll, account) so single-choice polls cannot get duplicate votes
        pollRepository.lockVoter(poll.getId(), me.id());
        pollRepository.deleteMyVotes(poll.getId(), me.id());
        chosen.forEach(optionId -> pollVoteRepository.save(new PollVote(optionId, me.id(), poll.getId())));
        return assembler.toResponse(post, me);
    }

    // ---------- groups ----------

    @Transactional
    public PostResponse createInGroup(AuthUser me, Long groupId, PostRequest req) {
        socialGuard.requireActive(me.id());
        if (!groupAccessChecker.canPostInGroup(me.id(), groupId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để đăng bài");
        }
        Post post = new Post();
        post.setAuthorId(me.id());
        post.setGroupId(groupId);
        post.setAnonymous(req.anonymous());                  // fixed from now on: update() never touches it
        apply(post, req, me.id());
        post.setVisibility(PostVisibility.PUBLIC);           // decision 4
        postRepository.save(post);
        createPoll(post, req.poll());
        textService.afterPostSaved(me, post, null);
        return assembler.toResponse(post, me);
    }

    @Transactional(readOnly = true)
    public CursorPage<PostResponse> groupPosts(AuthUser viewer, Long groupId, Long before, int size) {
        requireGroupViewable(viewer, groupId);
        List<Post> rows;
        if (viewer.role() == AccountRole.ADMIN) {
            rows = postRepository.findGroupPostsForAdmin(groupId, PostStatus.VISIBLE, cursor(before), Limit.of(size + 1));
        } else {
            List<Long> blocked = blockRepository.findIdsBlockedWith(viewer.id());
            rows = postRepository.findGroupPosts(groupId, PostStatus.VISIBLE, cursor(before),
                    blocked.isEmpty() ? List.of(-1L) : blocked, AccountStatus.ACTIVE, Limit.of(size + 1));
        }
        return toPage(rows, size, viewer);
    }

    // ---------- reading ----------

    @Transactional(readOnly = true)
    public PostResponse get(AuthUser viewer, Long postId) {
        Post post = postLookup.requireViewable(viewer, postId);
        return assembler.toResponse(post, viewer);
    }

    @Transactional(readOnly = true)
    public CursorPage<PostResponse> feed(AuthUser me, Long before, int size) {
        List<Post> rows = postRepository.findFeed(me.id(), true, cursor(before), size + 1);
        return toPage(rows, size, me);
    }

    /** "Following": posts by friends, people I follow and in groups I joined; never my own. */
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> followingFeed(AuthUser me, Long before, int size) {
        List<Post> rows = postRepository.findFeed(me.id(), false, cursor(before), size + 1);
        return toPage(rows, size, me);
    }

    /** "Saved": most recently saved first, keyed by monotonic saved_posts.id. */
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> savedFeed(AuthUser me, Long before, int size) {
        List<Post> rows = postRepository.findSaved(me.id(), positiveCursor(before), size + 1);
        return toKeyPage(rows, size, me, last -> savedPostRepository.findCursorId(me.id(), last.getId()));
    }

    /** "Liked": most recently liked first, keyed by monotonic post_likes.id. */
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> likedFeed(AuthUser me, Long before, int size) {
        List<Post> rows = postRepository.findLiked(me.id(), positiveCursor(before), size + 1);
        return toKeyPage(rows, size, me, last -> likeRepository.findCursorId(last.getId(), me.id()));
    }

    @Transactional(readOnly = true)
    public CursorPage<PostResponse> userPosts(AuthUser viewer, Long authorId, Long before, int size) {
        boolean self = viewer.id().equals(authorId);
        boolean admin = viewer.role() == AccountRole.ADMIN;
        if (!self && !admin
                && (!socialGuard.isActive(authorId) || socialGuard.isBlocked(viewer.id(), authorId))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        List<Post> rows = postRepository.findProfilePosts(authorId, PostStatus.VISIBLE,
                accessPolicy.visibleOnProfile(viewer, authorId), cursor(before), Limit.of(size + 1));
        return toPage(rows, size, viewer);
    }

    /** The "Photos" tab: images from the user's profile posts the viewer may see, newest first. */
    @Transactional(readOnly = true)
    public PageResponse<ProfilePhoto> userPhotos(AuthUser viewer, Long authorId, int page, int size) {
        boolean self = viewer.id().equals(authorId);
        boolean admin = viewer.role() == AccountRole.ADMIN;
        if (!self && !admin
                && (!socialGuard.isActive(authorId) || socialGuard.isBlocked(viewer.id(), authorId))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        Page<ProfilePhotoRow> rows = postRepository.findProfilePhotos(authorId, PostStatus.VISIBLE,
                accessPolicy.visibleOnProfile(viewer, authorId), FileType.IMAGE, PageRequest.of(page, size));
        return PageResponse.of(rows, rows.getContent().stream()
                .map(r -> new ProfilePhoto(new FileResponse(r.file().getId(), fileStorageService.publicUrl(r.file()),
                        r.file().getOriginalName(), r.file().getFileType().name(), r.file().getSize()),
                        r.postId(), r.postedAt()))
                .toList());
    }

    // ---------- helpers ----------

    /** Validates the request and copies it onto the post (used by both create and edit). */
    private void apply(Post post, PostRequest req, Long me) {
        if (req.postType() == PostType.SHARE) {
            throw bad("Loại bài viết không hợp lệ");
        }
        String content = (req.content() == null || req.content().isBlank()) ? null : req.content().trim();
        List<Long> fileIds = req.fileIds() == null ? List.of() : req.fileIds().stream().distinct().toList();
        List<Long> tagIds = req.tagIds() == null ? List.of() : req.tagIds().stream().distinct().toList();

        if (content == null && fileIds.isEmpty()) {
            throw bad("Bài viết cần có nội dung hoặc tệp đính kèm");
        }
        if (req.postType() == PostType.QUESTION && content == null) {
            throw bad("Câu hỏi cần có nội dung");
        }

        post.setContent(content);
        post.setPostType(req.postType());
        post.setVisibility(req.visibility());
        post.setCourse(req.courseId() == null ? null
                : courseRepository.findById(req.courseId()).orElseThrow(() -> bad("Học phần không tồn tại")));

        List<Tag> tags = tagRepository.findAllById(tagIds);
        if (tags.size() != tagIds.size()) {
            throw bad("Thẻ chủ đề không tồn tại");
        }
        post.getTags().clear();
        post.getTags().addAll(tags);

        post.getAttachments().clear();
        post.getAttachments().addAll(fileStorageService.getOwnedFiles(fileIds, me));
    }

    private Post requireOwnPost(AuthUser me, Long postId) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() != PostStatus.DELETED)
                .orElseThrow(this::notFound);
        if (!post.getAuthorId().equals(me.id())) {
            if (!accessPolicy.canView(me, post)) {
                throw notFound();
            }
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này");
        }
        if (post.getStatus() == PostStatus.HIDDEN) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bài viết đã bị quản trị viên ẩn");
        }
        return post;
    }

    private void requireGroupViewable(AuthUser viewer, Long groupId) {
        boolean admin = viewer.role() == AccountRole.ADMIN;
        StudyGroup group = groupRepository.findById(groupId)
                .filter(g -> g.getStatus() == GroupStatus.ACTIVE || (admin && g.getStatus() == GroupStatus.LOCKED))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Nhóm không tồn tại"));
        if (!admin && !groupAccessChecker.canViewGroupContent(viewer.id(), group.getId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần tham gia nhóm để xem bài viết");
        }
    }

    private boolean isCommentChainVisible(Comment c, Long viewerId) {
        Comment cur = c;
        for (int hop = 0; hop < 3 && cur != null; hop++) {
            if (cur.getStatus() != CommentStatus.VISIBLE
                    || !socialGuard.isActive(cur.getAuthorId())
                    || (!cur.isAnonymous() && socialGuard.isBlocked(viewerId, cur.getAuthorId()))) {
                return false;
            }
            if (cur.getParentId() == null) return true;
            cur = commentRepository.findById(cur.getParentId()).orElse(null);
        }
        return false;
    }

    private void removeAcceptedAnswerNotification(Long commentId, Long postId) {
        commentRepository.findById(commentId).ifPresent(old ->
                notificationService.removeByTarget(old.getAuthorId(), NotificationType.ANSWER_ACCEPTED, "POST", postId));
    }

    private void requireGroupWriteAccess(AuthUser me, Post post) {
        if (post.getGroupId() != null && !groupAccessChecker.canPostInGroup(me.id(), post.getGroupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để thực hiện thao tác này");
        }
    }

    private CursorPage<PostResponse> toPage(List<Post> rows, int size, AuthUser viewer) {
        boolean hasMore = rows.size() > size;              // we asked for size + 1 rows
        List<Post> posts = hasMore ? rows.subList(0, size) : rows;
        Long next = hasMore ? posts.get(posts.size() - 1).getId() : null;
        return new CursorPage<>(assembler.toResponses(posts, viewer), next);
    }

    private long cursor(Long before) {
        return before == null ? Long.MAX_VALUE : before;
    }

    private long positiveCursor(Long before) {
        if (before == null) return Long.MAX_VALUE;
        if (before <= 0) throw bad("Con trỏ phân trang không hợp lệ");
        return before;
    }

    private CursorPage<PostResponse> toKeyPage(List<Post> rows, int size, AuthUser viewer,
                                               Function<Post, Optional<Long>> keyOf) {
        boolean hasMore = rows.size() > size;
        List<Post> posts = hasMore ? rows.subList(0, size) : rows;
        Long next = hasMore ? keyOf.apply(posts.get(posts.size() - 1)).orElse(null) : null;
        return new CursorPage<>(assembler.toResponses(posts, viewer), next);
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Bài viết không tồn tại hoặc bạn không có quyền xem");
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
