package vn.neu.edu.social.report.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.TextEntities;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportTargetType;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every report points at one of five kinds of thing. This turns (type, id) into what the rest of
 * the phase needs: who is responsible, what to show the admin, and where to link.
 */
@Component
@RequiredArgsConstructor
public class ReportTargetResolver {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final StudyGroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ProfileRepository profileRepository;
    private final AccountRepository accountRepository;
    private final MessageRepository messageRepository;

    @Transactional(readOnly = true)
    public Optional<ReportTarget> resolve(ReportTargetType type, Long id) {
        return switch (type) {
            case POST -> postRepository.findById(id).map(this::fromPost);
            case COMMENT -> commentRepository.findById(id).map(this::fromComment);
            case GROUP -> groupRepository.findById(id).map(g -> fromGroup(g, ownerOf(g)));
            case USER -> profileRepository.findById(id).map(this::fromUser);
            case MESSAGE -> messageRepository.findById(id).map(this::fromMessage);
        };
    }

    /** Batch-resolves targets for a page of reports in at most one query per present target type. */
    @Transactional(readOnly = true)
    public Map<Long, ReportTarget> resolveAll(Collection<Report> reports) {
        if (reports.isEmpty()) return Map.of();
        Map<ReportTargetType, Set<Long>> byType = new EnumMap<>(ReportTargetType.class);
        for (Report r : reports) {
            byType.computeIfAbsent(r.getTargetType(), k -> new HashSet<>()).add(r.getTargetId());
        }

        Map<Long, ReportTarget> posts = byType.containsKey(ReportTargetType.POST)
                ? postRepository.findAllById(byType.get(ReportTargetType.POST)).stream()
                        .collect(Collectors.toMap(Post::getId, this::fromPost))
                : Map.of();
        Map<Long, ReportTarget> comments = byType.containsKey(ReportTargetType.COMMENT)
                ? commentRepository.findAllById(byType.get(ReportTargetType.COMMENT)).stream()
                        .collect(Collectors.toMap(Comment::getId, this::fromComment))
                : Map.of();
        Map<Long, ReportTarget> groups = Map.of();
        if (byType.containsKey(ReportTargetType.GROUP)) {
            Set<Long> gids = byType.get(ReportTargetType.GROUP);
            Map<Long, Long> owners = groupMemberRepository.findByIdGroupIdInAndRole(gids, GroupRole.OWNER).stream()
                    .collect(Collectors.toMap(m -> m.getId().getGroupId(), m -> m.getId().getAccountId(), (a, b) -> a));
            groups = groupRepository.findAllById(gids).stream()
                    .collect(Collectors.toMap(StudyGroup::getId,
                            g -> fromGroup(g, owners.getOrDefault(g.getId(), g.getCreatedBy()))));
        }
        Map<Long, ReportTarget> users = byType.containsKey(ReportTargetType.USER)
                ? profileRepository.findAllWithAccountByIds(byType.get(ReportTargetType.USER)).stream()
                        .collect(Collectors.toMap(Profile::getAccountId, this::fromUser))
                : Map.of();
        Map<Long, ReportTarget> messages = byType.containsKey(ReportTargetType.MESSAGE)
                ? messageRepository.findAllById(byType.get(ReportTargetType.MESSAGE)).stream()
                        .collect(Collectors.toMap(Message::getId, this::fromMessage))
                : Map.of();

        Map<Long, ReportTarget> result = new HashMap<>();
        for (Report r : reports) {
            ReportTarget t = switch (r.getTargetType()) {
                case POST -> posts.get(r.getTargetId());
                case COMMENT -> comments.get(r.getTargetId());
                case GROUP -> groups.get(r.getTargetId());
                case USER -> users.get(r.getTargetId());
                case MESSAGE -> messages.get(r.getTargetId());
            };
            if (t != null) result.put(r.getId(), t);
        }
        return result;
    }

    /**
     * True when the target (and its owning author, post, and group) is still live and directly openable
     * by regular users — used to avoid emitting dead 404 direct links in REPORT_RESULT notifications.
     */
    @Transactional(readOnly = true)
    public boolean isDirectlyOpenable(ReportTarget t) {
        if (t == null || t.linkId() == null) return false;
        return switch (t.type()) {
            case MESSAGE -> false;
            case USER -> "ACTIVE".equals(t.state());
            case GROUP -> "ACTIVE".equals(t.state());
            case POST -> "VISIBLE".equals(t.state())
                    && postRepository.findById(t.id()).filter(this::isPostLive).isPresent();
            case COMMENT -> "VISIBLE".equals(t.state())
                    && commentRepository.findById(t.id())
                            .filter(c -> c.getStatus() == CommentStatus.VISIBLE && isActiveAccount(c.getAuthorId()))
                            .flatMap(c -> postRepository.findById(c.getPostId()))
                            .filter(this::isPostLive)
                            .isPresent();
        };
    }

    private boolean isPostLive(Post p) {
        if (p.getStatus() != PostStatus.VISIBLE || !isActiveAccount(p.getAuthorId())) {
            return false;
        }
        return p.getGroupId() == null
                || groupRepository.findById(p.getGroupId()).filter(g -> g.getStatus() == GroupStatus.ACTIVE).isPresent();
    }

    private boolean isActiveAccount(Long accountId) {
        return accountId != null && accountRepository.findStatusById(accountId)
                .filter(s -> s == AccountStatus.ACTIVE).isPresent();
    }

    private ReportTarget fromPost(Post p) {
        return new ReportTarget(ReportTargetType.POST, p.getId(), p.getAuthorId(),
                cut(p.getContent(), "[Bài viết không có nội dung văn bản]"), p.getStatus().name(), p.getId());
    }

    private ReportTarget fromComment(Comment c) {
        return new ReportTarget(ReportTargetType.COMMENT, c.getId(), c.getAuthorId(),
                cut(c.getContent(), "[Hình ảnh]"), c.getStatus().name(), c.getPostId());
    }

    private ReportTarget fromGroup(StudyGroup g, Long ownerId) {
        return new ReportTarget(ReportTargetType.GROUP, g.getId(), ownerId,
                g.getName(), g.getStatus().name(), g.getId());
    }

    private ReportTarget fromUser(Profile p) {
        return new ReportTarget(ReportTargetType.USER, p.getAccountId(), p.getAccountId(),
                p.getFullName(), p.getAccount().getStatus().name(), p.getAccountId());
    }

    private ReportTarget fromMessage(Message m) {
        if (m.isRecalled()) {
            return new ReportTarget(ReportTargetType.MESSAGE, m.getId(), m.getSenderId(),
                    "[Tin nhắn đã bị thu hồi]", "RECALLED", null);
        }
        return new ReportTarget(ReportTargetType.MESSAGE, m.getId(), m.getSenderId(),
                cut(messageText(m), ""), m.isHidden() ? "HIDDEN" : "SENT", null);
    }

    /** The current owner comes from group_members; created_by is only the original creator. */
    private Long ownerOf(StudyGroup g) {
        return groupMemberRepository.findByIdGroupIdInAndRole(List.of(g.getId()), GroupRole.OWNER).stream()
                .map(GroupMember::getId).map(id -> id.getAccountId()).findFirst().orElse(g.getCreatedBy());
    }

    private String messageText(Message m) {
        return switch (m.getMessageType()) {
            case TEXT -> m.getContent();
            case FILE -> "[Tệp đính kèm]";
            case POST -> "[Bài viết được chia sẻ]";
        };
    }

    private String cut(String text, String fallback) {
        if (text == null || text.isBlank()) return fallback;
        text = TextEntities.plain(text);                // "@[Tên](12)" -> "@Tên"
        return text.length() > 499 ? text.substring(0, 499) + "…" : text;
    }
}
