package vn.neu.edu.social.interaction.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.GroupAccessChecker;
import vn.neu.edu.social.interaction.dto.CommentRequest;
import vn.neu.edu.social.interaction.dto.CommentResponse;
import vn.neu.edu.social.interaction.dto.CommentUpdateRequest;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.dto.AttachmentItem;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import vn.neu.edu.social.interaction.dto.CommentLikeResponse;
import vn.neu.edu.social.interaction.entity.CommentLike;
import vn.neu.edu.social.interaction.repository.CommentLikeRepository;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.service.PostTextService;
import vn.neu.edu.social.post.service.TextEntities;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Known simplification: the post's commentCount includes comments by people blocked with the viewer,
 * while the lists here hide them.
 */
@Service
@RequiredArgsConstructor
public class CommentService {

    /** Stand-in for an empty "excluded" list (no account has ID -1). */
    private static final List<Long> NONE = List.of(-1L);

    /** Deepest allowed comment level (1 = top level). */
    private static final int MAX_DEPTH = 3;

    private final CommentRepository commentRepository;
    private final BlockRepository blockRepository;
    private final PostRepository postRepository;
    private final PostLookup postLookup;
    private final PostAccessPolicy postAccessPolicy;
    private final SocialGuard socialGuard;
    private final UserCardMapper userCards;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final StoredFileRepository fileRepository;
    private final GroupAccessChecker groupAccessChecker;
    private final CommentLikeRepository commentLikeRepository;
    private final PostTextService textService;

    // ---------- UC06 main flow and flow 3.3 ----------

    @Transactional
    public CommentResponse create(AuthUser me, Long postId, CommentRequest req) {
        socialGuard.requireActive(me.id());
        Post post = postLookup.requireInteractable(me, postId);
        if (post.getGroupId() != null && !groupAccessChecker.canPostInGroup(me.id(), post.getGroupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để bình luận");
        }
        if (req.anonymous() && post.getGroupId() == null) {
            throw bad("Chỉ có thể bình luận ẩn danh trong nhóm");
        }
        String content = blankToNull(req.content());
        if (content == null && req.imageFileId() == null) {
            throw bad("Bình luận cần có nội dung hoặc hình ảnh");
        }
        if (req.imageFileId() != null) {
            fileStorageService.getOwnedImage(req.imageFileId(), me.id());   // must be my own IMAGE file
        }

        Comment parent = null;
        if (req.parentId() != null) {
            commentRepository.lockPostComments(postId);
            parent = commentRepository.findById(req.parentId())
                    .filter(c -> c.getPostId().equals(postId) && isCommentChainVisible(c, me.id()))
                    .orElseThrow(() -> bad("Bình luận bạn trả lời không còn tồn tại"));
        }

        Comment c = new Comment();
        c.setPostId(postId);
        c.setAuthorId(me.id());
        c.setAnonymous(req.anonymous());
        c.setContent(content);
        c.setImageFileId(req.imageFileId());
        if (parent != null) {
            // Three levels max: a reply to a level-3 comment goes under its level-2 parent instead
            c.setParentId(levelOf(parent) >= MAX_DEPTH ? parent.getParentId() : parent.getId());
        }
        commentRepository.save(c);

        // Step 8 and flow 3.3: notify the person replied to, and the post owner (once each)
        String preview = preview(c.getContent());
        List<Long> notified = new ArrayList<>();
        if (parent != null) {
            notifyComment(me, post, c.isAnonymous(), NotificationType.REPLY, parent.getAuthorId(), postId,
                    "đã trả lời bình luận của bạn: " + preview, null);
            notified.add(parent.getAuthorId());
        }
        if (parent == null || !parent.getAuthorId().equals(post.getAuthorId())) {
            notifyComment(me, post, c.isAnonymous(), NotificationType.COMMENT, post.getAuthorId(), postId,
                    "đã bình luận về bài viết của bạn: " + preview, "đã bình luận về bài viết của bạn");
            notified.add(post.getAuthorId());
        }
        textService.afterCommentSaved(me, post, c.getContent(), null, c.isAnonymous(), notified);
        return toResponses(List.of(c), me, post, Map.of()).get(0);
    }

    /**
     * An anonymous comment must not name its author in the notification, and with no actor
     * NotificationService can no longer skip "notify yourself", so that check is done here.
     * Also verifies the recipient is active and can still view the post (never leaks private group activity).
     */
    private void notifyComment(AuthUser me, Post post, boolean anonymous, NotificationType type, Long recipientId,
                               Long postId, String action, String groupedAction) {
        if (recipientId.equals(me.id())
                || socialGuard.isBlocked(me.id(), recipientId)
                || !socialGuard.isActive(recipientId)
                || !postAccessPolicy.canView(new AuthUser(recipientId, null, AccountRole.USER), post)) {
            return;
        }
        if (anonymous) {
            notificationService.notify(recipientId, null, type, "POST", postId,
                    "Một thành viên ẩn danh " + action);
        } else {
            notificationService.notify(recipientId, me.id(), type, "POST", postId, action,
                    groupedAction == null ? action : groupedAction);
        }
    }

    // ---------- likes ----------

    @Transactional
    public CommentLikeResponse like(AuthUser me, Long commentId) {
        socialGuard.requireActive(me.id());
        Comment c = requireVisible(commentId);
        Post post = postLookup.requireInteractable(me, c.getPostId());
        if (post.getGroupId() != null && !groupAccessChecker.canPostInGroup(me.id(), post.getGroupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để thích bình luận");
        }
        if (!isCommentChainVisible(c, me.id())) {
            throw notFound();
        }
        if (commentLikeRepository.insertIgnore(commentId, me.id()) > 0
                && !socialGuard.isBlocked(me.id(), c.getAuthorId())
                && socialGuard.isActive(c.getAuthorId())
                && postAccessPolicy.canView(new AuthUser(c.getAuthorId(), null, AccountRole.USER), post)) {
            notificationService.notify(c.getAuthorId(), me.id(), NotificationType.LIKE, "COMMENT", commentId,
                    "đã thích bình luận của bạn: " + preview(c.getContent()), "đã thích bình luận của bạn");
        }
        return new CommentLikeResponse(true, commentLikeRepository.countByIdCommentId(commentId));
    }

    @Transactional
    public CommentLikeResponse unlike(AuthUser me, Long commentId) {
        Comment c = requireVisible(commentId);
        postLookup.requireViewable(me, c.getPostId());
        if (!isCommentChainVisible(c, me.id())) {
            throw notFound();
        }
        CommentLike.Id id = new CommentLike.Id(commentId, me.id());
        if (commentLikeRepository.deleteIfExists(id) > 0) {
            notificationService.remove(c.getAuthorId(), me.id(), NotificationType.LIKE, "COMMENT", commentId);
        }
        return new CommentLikeResponse(false, commentLikeRepository.countByIdCommentId(commentId));
    }

    // ---------- reading ----------

    @Transactional(readOnly = true)
    public CursorPage<CommentResponse> topLevel(AuthUser me, Long postId, Long before, int size) {
        Post post = postLookup.requireViewable(me, postId);
        List<Long> excluded = excludedAuthors(me);
        long cursor = before == null ? Long.MAX_VALUE : before;
        List<Comment> rows = (me.role() == AccountRole.ADMIN)
                ? commentRepository.findTopLevelForAdmin(postId, CommentStatus.VISIBLE, cursor, Limit.of(size + 1))
                : commentRepository.findTopLevel(postId, CommentStatus.VISIBLE, cursor, excluded, Limit.of(size + 1));
        return page(rows, size, me, post, excluded);
    }

    @Transactional(readOnly = true)
    public CursorPage<CommentResponse> replies(AuthUser me, Long commentId, Long after, int size) {
        boolean admin = me.role() == AccountRole.ADMIN;
        Comment parent = commentRepository.findById(commentId)
                .filter(c -> c.getStatus() == CommentStatus.VISIBLE)
                .filter(c -> admin || isCommentChainVisible(c, me.id()))
                .orElseThrow(this::notFound);
        Post post = postLookup.requireViewable(me, parent.getPostId());
        if (levelOf(parent) >= MAX_DEPTH) {
            return new CursorPage<>(List.of(), null);        // level-3 comments cannot have replies
        }
        List<Long> excluded = excludedAuthors(me);
        long cursor = after == null ? 0L : after;
        List<Comment> rows = admin
                ? commentRepository.findRepliesForAdmin(commentId, CommentStatus.VISIBLE, cursor, Limit.of(size + 1))
                : commentRepository.findReplies(commentId, CommentStatus.VISIBLE, cursor, excluded, Limit.of(size + 1));
        return page(rows, size, me, post, excluded);
    }

    // ---------- UC06 flows 3.4 and 3.5 ----------

    @Transactional
    public CommentResponse update(AuthUser me, Long commentId, CommentUpdateRequest req) {
        Comment c = requireVisible(commentId);
        if (!c.getAuthorId().equals(me.id())) {
            throw forbidden();
        }
        Post post = postLookup.requireInteractable(me, c.getPostId());
        if (post.getGroupId() != null && !groupAccessChecker.canPostInGroup(me.id(), post.getGroupId())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để sửa bình luận");
        }
        String content = blankToNull(req.content());
        if (content == null && c.getImageFileId() == null) {
            throw bad("Bình luận cần có nội dung hoặc hình ảnh");
        }
        String oldContent = c.getContent();
        c.setContent(content);
        c.setUpdatedAt(LocalDateTime.now());
        textService.afterCommentSaved(me, post, content, oldContent, c.isAnonymous(), List.of());

        long replies = commentRepository.countReplies(List.of(c.getId()), CommentStatus.VISIBLE, excludedAuthors(me))
                .stream().findFirst().map(IdCount::getTotal).orElse(0L);
        return toResponses(List.of(c), me, post, Map.of(c.getId(), replies)).get(0);
    }

    @Transactional
    public void delete(AuthUser me, Long commentId) {
        long postId = commentRepository.findPostIdById(commentId).orElseThrow(this::notFound);
        commentRepository.lockPostComments(postId);
        Comment c = requireVisible(commentId);

        Post post = postRepository.findById(c.getPostId())
                .filter(p -> p.getStatus() != PostStatus.DELETED)
                .orElseThrow(this::notFound);
        if (post.getGroupId() != null && groupAccessChecker.isDeletedGroup(post.getGroupId())) {
            throw notFound();
        }
        boolean admin = me.role() == AccountRole.ADMIN;
        boolean groupModerator = isGroupModerator(me, post);
        boolean commentAuthor = c.getAuthorId().equals(me.id());
        // A kicked/banned post author in a PUBLIC group may not delete other members' comments
        boolean postAuthor = post.getAuthorId().equals(me.id())
                && (post.getGroupId() == null || groupAccessChecker.canPostInGroup(me.id(), post.getGroupId()));

        if (!admin && !groupModerator) {
            if (!postAccessPolicy.canView(me, post)) {
                throw notFound();
            }
            if (!commentAuthor && !postAuthor) {
                throw forbidden();
            }
            if (post.getStatus() == PostStatus.HIDDEN) {
                throw new AppException(HttpStatus.FORBIDDEN, "Bài viết đã bị quản trị viên ẩn");
            }
        } else if (!admin && post.getStatus() == PostStatus.HIDDEN) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bài viết đã bị quản trị viên ẩn");
        }

        List<Long> toForget = new ArrayList<>();
        toForget.add(c.getId());
        toForget.addAll(commentRepository.findDescendantIds(c.getId()));
        c.setStatus(CommentStatus.DELETED);
        // Replies and replies-of-replies go with it. Post commentCount is counted from VISIBLE rows,
        // so it drops by the whole subtree automatically.
        commentRepository.updateStatusOfDescendants(c.getId(), CommentStatus.DELETED);
        notificationService.forgetTargets("COMMENT", toForget);
    }

    // ---------- helpers ----------

    private CursorPage<CommentResponse> page(List<Comment> rows, int size, AuthUser me, Post post,
                                             List<Long> excluded) {
        boolean hasMore = rows.size() > size;              // we asked for size + 1 rows
        List<Comment> items = hasMore ? rows.subList(0, size) : rows;
        Long next = hasMore ? items.get(items.size() - 1).getId() : null;

        // Level-1 and level-2 comments can have replies; asking for level 3 just yields no rows (count 0)
        List<Long> ids = items.stream().map(Comment::getId).toList();
        List<IdCount> rawCounts = ids.isEmpty() ? List.of()
                : (me.role() == AccountRole.ADMIN)
                        ? commentRepository.countRepliesForAdmin(ids, CommentStatus.VISIBLE)
                        : commentRepository.countReplies(ids, CommentStatus.VISIBLE, excluded);
        Map<Long, Long> replyCounts = rawCounts.stream()
                .collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));

        return new CursorPage<>(toResponses(items, me, post, replyCounts), next);
    }

    private List<CommentResponse> toResponses(List<Comment> comments, AuthUser me, Post post,
                                              Map<Long, Long> replyCounts) {
        Map<Long, UserCard> authors = userCards.load(
                comments.stream().map(Comment::getAuthorId).collect(Collectors.toSet()));
        boolean admin = me.role() == AccountRole.ADMIN;
        boolean postVisible = post.getStatus() == PostStatus.VISIBLE;
        boolean canWriteInGroup = post.getGroupId() == null || groupAccessChecker.canPostInGroup(me.id(), post.getGroupId());
        // Align capability flags with delete() / update() / acceptAnswer() rules
        boolean groupModerator = isGroupModerator(me, post);
        boolean canDeleteAny = admin || (postVisible && (groupModerator
                || (post.getAuthorId().equals(me.id()) && canWriteInGroup)));
        boolean asker = post.getPostType() == PostType.QUESTION && post.getAuthorId().equals(me.id())
                && postVisible && canWriteInGroup;

        // One query for all the pictures on this page
        Map<Long, StoredFile> images = fileRepository.findAllById(
                        comments.stream().map(Comment::getImageFileId).filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(StoredFile::getId, f -> f));
        List<Long> ids = comments.stream().map(Comment::getId).toList();
        Map<Long, Long> likes = ids.isEmpty() ? Map.of()
                : commentLikeRepository.countByCommentIds(ids).stream()
                        .collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
        Set<Long> liked = ids.isEmpty() ? Set.of() : new HashSet<>(commentLikeRepository.findLikedCommentIds(me.id(), ids));

        return comments.stream()
                .filter(c -> admin || c.isAnonymous() || authors.containsKey(c.getAuthorId()))
                .map(c -> {
                    boolean mine = c.getAuthorId().equals(me.id());
                    boolean canEdit = mine && postVisible && canWriteInGroup;
                    boolean canDelete = canDeleteAny || (mine && postVisible);
                    // Anonymous: never put the real author (or their id) in the response
                    UserCard author = c.isAnonymous() ? UserCard.ANONYMOUS
                            : authors.getOrDefault(c.getAuthorId(), new UserCard(c.getAuthorId(), "Người dùng", null));
                    StoredFile img = c.getImageFileId() == null ? null : images.get(c.getImageFileId());
                    AttachmentItem image = img == null ? null
                            : new AttachmentItem(img.getId(), img.getFileType().name(), img.getOriginalName(),
                                    img.getSize(), fileStorageService.publicUrl(img));
                    return new CommentResponse(c.getId(), c.getPostId(), c.getParentId(),
                            author, c.isAnonymous(), c.getContent(), image, c.getCreatedAt(), c.getUpdatedAt(),
                            replyCounts.getOrDefault(c.getId(), 0L), canEdit, canDelete,
                            likes.getOrDefault(c.getId(), 0L), liked.contains(c.getId()),
                            c.getId().equals(post.getAcceptedCommentId()),
                            asker && !mine);
                })
                .toList();
    }

    private boolean isCommentChainVisible(Comment c, Long viewerId) {
        Comment cur = c;
        for (int hop = 0; hop < MAX_DEPTH && cur != null; hop++) {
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

    private boolean isGroupModerator(AuthUser me, Post post) {
        return post.getGroupId() != null && groupAccessChecker.isModerator(me.id(), post.getGroupId());
    }

    private List<Long> excludedAuthors(AuthUser me) {
        List<Long> ids = blockRepository.findIdsBlockedWith(me.id());
        return ids.isEmpty() ? NONE : ids;
    }

    private Comment requireVisible(Long id) {
        return commentRepository.findById(id)
                .filter(c -> c.getStatus() == CommentStatus.VISIBLE)
                .orElseThrow(this::notFound);
    }

    /** 1 for a top-level comment, 2 for a reply to it, 3 for a reply to that (at most two lookups). */
    private int levelOf(Comment c) {
        int level = 1;
        Comment cur = c;
        while (cur.getParentId() != null && level < MAX_DEPTH) {
            level++;
            cur = commentRepository.findById(cur.getParentId()).orElseThrow(this::notFound);
        }
        return level;
    }

    private String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private String preview(String text) {
        if (text == null) return "\"[Hình ảnh]\"";                 // image-only comment
        String oneLine = TextEntities.plain(text).replaceAll("\\s+", " ");
        return "\"" + (oneLine.length() > 50 ? oneLine.substring(0, 50) + "..." : oneLine) + "\"";
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Bình luận không tồn tại");
    }

    private AppException forbidden() {
        return new AppException(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này");
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
