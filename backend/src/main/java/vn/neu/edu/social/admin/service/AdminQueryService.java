package vn.neu.edu.social.admin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.admin.dto.AdminAccountItem;
import vn.neu.edu.social.admin.dto.AdminCourseItem;
import vn.neu.edu.social.admin.dto.AdminGroupItem;
import vn.neu.edu.social.admin.dto.AdminLogItem;
import vn.neu.edu.social.admin.dto.AdminPostItem;
import vn.neu.edu.social.admin.dto.AdminReportItem;
import vn.neu.edu.social.admin.dto.DashboardResponse;
import vn.neu.edu.social.admin.entity.AdminLog;
import vn.neu.edu.social.admin.repository.AdminLogRepository;
import vn.neu.edu.social.admin.repository.AdminStatsRepository;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.TextEntities;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;
import vn.neu.edu.social.report.repository.ReportRepository;
import vn.neu.edu.social.report.service.ReportTargetResolver;
import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminQueryService {

    private final ReportRepository reportRepository;
    private final ReportTargetResolver resolver;
    private final AdminLogRepository adminLogRepository;
    private final AdminStatsRepository statsRepository;
    private final ProfileRepository profileRepository;
    private final StudyGroupRepository groupRepository;
    private final PostRepository postRepository;
    private final CourseRepository courseRepository;

    public DashboardResponse dashboard() {
        AdminStatsRepository.TotalsRow t = statsRepository.totals();
        return new DashboardResponse(
                new DashboardResponse.Totals(t.getActiveUsers(), t.getLockedUsers(), t.getVisiblePosts(),
                        t.getHiddenPosts(), t.getComments(), t.getActiveGroups(), t.getLockedGroups(),
                        t.getPendingReports(), t.getHandledReports()),
                statsRepository.daily(LocalDate.now()).stream()
                        .map(d -> new DashboardResponse.Daily(d.getDay(), d.getNewUsers(),
                                d.getNewPosts(), d.getNewReports()))
                        .toList());
    }

    public PageResponse<AdminReportItem> reports(ReportStatus status, ReportTargetType type,
                                                 int page, int size) {
        Page<Report> p = reportRepository.search(
                status == null ? EnumSet.allOf(ReportStatus.class) : EnumSet.of(status),
                type == null ? EnumSet.allOf(ReportTargetType.class) : EnumSet.of(type),
                PageRequest.of(page, size));

        Map<Long, ReportTarget> targets = resolver.resolveAll(p.getContent());
        Set<Long> accountIds = new HashSet<>();
        Map<ReportTargetType, Set<Long>> targetIdsByType = new EnumMap<>(ReportTargetType.class);
        for (Report r : p) {
            accountIds.add(r.getReporterId());
            if (r.getHandlerId() != null) accountIds.add(r.getHandlerId());
            targetIdsByType.computeIfAbsent(r.getTargetType(), k -> new HashSet<>()).add(r.getTargetId());
            ReportTarget t = targets.get(r.getId());
            if (t != null && t.ownerId() != null) accountIds.add(t.ownerId());
        }
        Map<Long, UserCard> cards = cards(accountIds);

        // Batch pending counts per target type (at most 5 queries instead of N)
        Map<ReportTargetType, Map<Long, Long>> pendingCounts = new EnumMap<>(ReportTargetType.class);
        for (var entry : targetIdsByType.entrySet()) {
            Map<Long, Long> counts = reportRepository.countByTargets(
                            entry.getKey(), entry.getValue(), ReportStatus.PENDING).stream()
                    .collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
            pendingCounts.put(entry.getKey(), counts);
        }

        List<AdminReportItem> items = p.stream().map(r -> {
            ReportTarget t = targets.get(r.getId());
            long pendingForTarget = pendingCounts
                    .getOrDefault(r.getTargetType(), Map.of())
                    .getOrDefault(r.getTargetId(), 0L);
            String preview = r.getTargetPreview() != null ? r.getTargetPreview()
                    : (t == null ? "[Đối tượng không còn tồn tại]" : t.preview());
            return new AdminReportItem(r.getId(), r.getTargetType().name(), r.getTargetId(),
                    r.getReason().name(), r.getDescription(), r.getStatus().name(),
                    cards.get(r.getReporterId()),
                    t == null || t.ownerId() == null ? null : cards.get(t.ownerId()),
                    preview,
                    t == null ? "MISSING" : t.state(),
                    t == null ? null : t.linkId(),
                    pendingForTarget,
                    r.getNote(),
                    r.getHandlerId() == null ? null : cards.get(r.getHandlerId()),
                    r.getCreatedAt(), r.getHandledAt());
        }).toList();
        return PageResponse.of(p, items);
    }

    public PageResponse<AdminAccountItem> accounts(String q, AccountStatus status, int page, int size) {
        // Deleted accounts are only listed when asked for explicitly
        Page<Profile> p = profileRepository.searchForAdmin(AccountRole.USER,
                status == null ? EnumSet.complementOf(EnumSet.of(AccountStatus.DELETED)) : EnumSet.of(status),
                pattern(q), PageRequest.of(page, size));
        List<AdminAccountItem> items = p.stream().map(pr -> {
            Account a = pr.getAccount();
            return new AdminAccountItem(pr.getAccountId(), pr.getFullName(), a.getEmail(),
                    pr.getStudentCode(), pr.getAvatarUrl(), a.getStatus().name(), a.getCreatedAt(),
                    a.getLockedUntil());
        }).toList();
        return PageResponse.of(p, items);
    }

    public PageResponse<AdminGroupItem> groups(String q, GroupStatus status, int page, int size) {
        Page<StudyGroup> p = groupRepository.searchForAdmin(
                status == null ? EnumSet.of(GroupStatus.ACTIVE, GroupStatus.LOCKED) : EnumSet.of(status),
                pattern(q), PageRequest.of(page, size));
        List<AdminGroupItem> items = p.stream()
                .map(g -> new AdminGroupItem(g.getId(), g.getName(), g.getPrivacy().name(),
                        g.getStatus().name(), g.getCreatedAt()))
                .toList();
        return PageResponse.of(p, items);
    }

    /** reported: null = any, true = has pending reports, false = has none. DELETED posts never show. */
    public PageResponse<AdminPostItem> posts(String q, String author, PostStatus status, Boolean reported,
                                             int page, int size) {
        if (status == PostStatus.DELETED) {
            return new PageResponse<>(List.of(), page, size, 0, false);
        }
        Page<Post> p = postRepository.searchForAdmin(
                status == null ? EnumSet.of(PostStatus.VISIBLE, PostStatus.HIDDEN) : EnumSet.of(status),
                pattern(q), pattern(author), reported == null ? 0 : reported ? 1 : 2,
                ReportTargetType.POST, ReportStatus.PENDING, PageRequest.of(page, size));

        List<Long> ids = p.stream().map(Post::getId).toList();
        Map<Long, Long> reports = ids.isEmpty() ? Map.of()
                : reportRepository.countByTargets(ReportTargetType.POST, ids, ReportStatus.PENDING).stream()
                        .collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
        Map<Long, UserCard> authors = cards(p.stream().map(Post::getAuthorId).collect(Collectors.toSet()));
        Set<Long> groupIds = p.stream().map(Post::getGroupId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> groups = groupIds.isEmpty() ? Map.of()
                : groupRepository.findAllById(groupIds).stream()
                        .collect(Collectors.toMap(StudyGroup::getId, StudyGroup::getName));

        List<AdminPostItem> items = p.stream()
                .map(post -> new AdminPostItem(post.getId(), excerpt(post), post.getPostType().name(),
                        post.isAnonymous(), authors.get(post.getAuthorId()), post.getGroupId(),
                        post.getGroupId() == null ? null : groups.get(post.getGroupId()), post.getStatus().name(),
                        reports.getOrDefault(post.getId(), 0L), post.getCreatedAt()))
                .toList();
        return PageResponse.of(p, items);
    }

    private String excerpt(Post post) {
        String text = post.getContent();
        if (text == null || text.isBlank()) {
            return post.getPostType() == PostType.SHARE ? "[Bài viết được chia sẻ]"
                    : "[Bài viết không có nội dung văn bản]";
        }
        text = TextEntities.plain(text).strip().replaceAll("\\s+", " ");
        return text.length() > 160 ? text.substring(0, 160) + "…" : text;
    }

    public PageResponse<AdminCourseItem> courses(String q, Long facultyId, int page, int size) {
        Page<AdminCourseItem> p = courseRepository.searchForAdmin(pattern(q), facultyId,
                PostStatus.DELETED, GroupStatus.DELETED, PageRequest.of(page, size));
        return PageResponse.of(p, p.getContent());
    }

    public PageResponse<AdminLogItem> logs(int page, int size) {
        Page<AdminLog> p = adminLogRepository.findAllByOrderByIdDesc(PageRequest.of(page, size));
        Map<Long, UserCard> cards = cards(p.stream().map(AdminLog::getAdminId).collect(Collectors.toSet()));
        List<AdminLogItem> items = p.stream()
                .map(l -> new AdminLogItem(l.getId(), cards.get(l.getAdminId()), l.getAction().name(),
                        l.getTargetType(), l.getTargetId(), l.getReportId(), l.getNote(), l.getCreatedAt()))
                .toList();
        return PageResponse.of(p, items);
    }

    /** Unlike UserCardMapper, this also returns locked accounts: the admin must see who they are. */
    private Map<Long, UserCard> cards(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return profileRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Profile::getAccountId,
                        p -> new UserCard(p.getAccountId(), p.getFullName(), p.getAvatarUrl())));
    }

    /** LIKE pattern for "contains q". A typed %, _ or \ is matched literally (the queries use escape '\'). */
    private String pattern(String q) {
        String text = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
