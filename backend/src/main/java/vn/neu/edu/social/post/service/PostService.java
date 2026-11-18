package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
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

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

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
    private final BlockRepository blockRepository;
    private final SavedPostRepository savedPostRepository;
    private final PostLikeRepository likeRepository;
    private final NotificationService notificationService;

    private static final LocalDateTime EPOCH = LocalDateTime.of(1970, 1, 1, 0, 0);
    private static final LocalDateTime FAR_FUTURE = LocalDateTime.of(9999, 12, 31, 0, 0);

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
        return assembler.toResponse(post, me);
    }

    // ---------- UC03 flow 3.1: edit ----------

    @Transactional
    public PostResponse update(AuthUser me, Long postId, PostRequest req) {
        Post post = requireOwnPost(me, postId);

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
        }
        if (post.getGroupId() != null) {
            post.setVisibility(PostVisibility.PUBLIC);      // group posts are always public (decision 4)
        }
        post.setUpdatedAt(LocalDateTime.now());
        return assembler.toResponse(post, me);
    }

    /** The author, or the owner of the post's group, may delete (decision 5). Soft delete. */
    @Transactional
    public void delete(AuthUser me, Long postId) {
        Post post = postRepository.findById(postId)
                .filter(p -> p.getStatus() != PostStatus.DELETED)
                .orElseThrow(this::notFound);
        boolean author = post.getAuthorId().equals(me.id());
        boolean groupOwner = post.getGroupId() != null && groupAccessChecker.isOwner(me.id(), post.getGroupId());
        if (!author && !groupOwner) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền xóa bài viết này");
        }
        post.setStatus(PostStatus.DELETED);
        notificationService.forgetTargets("POST", List.of(postId));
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
        return assembler.toResponse(post, me);
    }

    @Transactional(readOnly = true)
    public CursorPage<PostResponse> groupPosts(AuthUser viewer, Long groupId, Long before, int size) {
        if (viewer.role() != AccountRole.ADMIN && !groupAccessChecker.canViewGroupContent(viewer.id(), groupId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần tham gia nhóm để xem bài viết");
        }
        List<Long> blocked = blockRepository.findIdsBlockedWith(viewer.id());
        List<Post> rows = postRepository.findGroupPosts(groupId, PostStatus.VISIBLE, cursor(before),
                blocked.isEmpty() ? List.of(-1L) : blocked, AccountStatus.ACTIVE, Limit.of(size + 1));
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

    /** "Saved": most recently saved first. The cursor is the save time (see {@link #timeCursor}). */
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> savedFeed(AuthUser me, Long before, int size) {
        List<Post> rows = postRepository.findSaved(me.id(), timeCursor(before), size + 1);
        return toTimePage(rows, size, me, last -> savedPostRepository
                .findById(new SavedPostId(me.id(), last.getId())).map(SavedPost::getCreatedAt));
    }

    /** "Liked": most recently liked first. The cursor is the like time (see {@link #timeCursor}). */
    @Transactional(readOnly = true)
    public CursorPage<PostResponse> likedFeed(AuthUser me, Long before, int size) {
        List<Post> rows = postRepository.findLiked(me.id(), timeCursor(before), size + 1);
        return toTimePage(rows, size, me, last -> likeRepository
                .findById(new PostLikeId(last.getId(), me.id())).map(PostLike::getCreatedAt));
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
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này");
        }
        if (post.getStatus() == PostStatus.HIDDEN) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bài viết đã bị quản trị viên ẩn");
        }
        return post;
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

    /**
     * Saved/liked feeds are ordered by when the user saved/liked, not by post id, so their cursor is
     * that timestamp as microseconds since 1970-01-01 (the column's precision). The client just
     * passes nextCursor back as "before", like on the other feeds.
     */
    private LocalDateTime timeCursor(Long before) {
        return before == null ? FAR_FUTURE : EPOCH.plus(before, ChronoUnit.MICROS);
    }

    private CursorPage<PostResponse> toTimePage(List<Post> rows, int size, AuthUser viewer,
                                                Function<Post, Optional<LocalDateTime>> actedAt) {
        boolean hasMore = rows.size() > size;
        List<Post> posts = hasMore ? rows.subList(0, size) : rows;
        Long next = hasMore
                ? actedAt.apply(posts.get(posts.size() - 1))
                        .map(t -> ChronoUnit.MICROS.between(EPOCH, t))
                        .orElse(null)           // un-saved/un-liked in between: just end the list
                : null;
        return new CursorPage<>(assembler.toResponses(posts, viewer), next);
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Bài viết không tồn tại hoặc bạn không có quyền xem");
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
