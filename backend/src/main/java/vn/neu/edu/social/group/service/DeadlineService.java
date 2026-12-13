package vn.neu.edu.social.group.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.group.dto.DeadlineRequest;
import vn.neu.edu.social.group.dto.DeadlineResponse;
import vn.neu.edu.social.group.dto.GroupRef;
import vn.neu.edu.social.group.entity.GroupDeadline;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupDeadlineRepository;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Deadlines of a study group: the owner and moderators add them, every member sees them. */
@Service
@RequiredArgsConstructor
public class DeadlineService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private static final int UPCOMING_DAYS = 30;
    private static final int MAX_UPCOMING = 50;

    private final GroupDeadlineRepository deadlineRepository;
    private final GroupMemberRepository memberRepository;
    private final StudyGroupRepository groupRepository;
    private final GroupService groupService;
    private final NotificationService notificationService;
    private final UserCardMapper userCards;

    /** past = false: still to come, soonest first; true: the last 20 that have passed. */
    @Transactional(readOnly = true)
    public List<DeadlineResponse> list(AuthUser me, Long groupId, boolean past) {
        groupService.requireContentAccess(me, groupId);
        LocalDateTime now = LocalDateTime.now();
        List<GroupDeadline> rows = past
                ? deadlineRepository.findTop20ByGroupIdAndDueAtBeforeOrderByDueAtDesc(groupId, now)
                : deadlineRepository.findTop50ByGroupIdAndDueAtGreaterThanEqualOrderByDueAtAsc(groupId, now);
        return toResponses(rows, me, false);
    }

    /** Coming deadlines (next 30 days) of every group I joined, for the home page. */
    @Transactional(readOnly = true)
    public List<DeadlineResponse> myUpcoming(AuthUser me) {
        LocalDateTime now = LocalDateTime.now();
        return toResponses(deadlineRepository.findUpcomingForMember(me.id(), MemberStatus.JOINED, GroupStatus.ACTIVE,
                now, now.plusDays(UPCOMING_DAYS), Limit.of(MAX_UPCOMING)), me, true);
    }

    @Transactional
    public DeadlineResponse create(AuthUser me, Long groupId, DeadlineRequest req) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        if (!req.dueAt().isAfter(LocalDateTime.now())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Hạn chót phải ở trong tương lai");
        }
        GroupDeadline d = new GroupDeadline();
        d.setGroupId(groupId);
        d.setTitle(req.title().trim());
        d.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        d.setDueAt(req.dueAt());
        d.setCreatedBy(me.id());
        deadlineRepository.save(d);

        String text = "đã thêm hạn chót \"" + d.getTitle() + "\" (" + d.getDueAt().format(WHEN) + ") trong nhóm \""
                + group.getName() + "\"";
        for (Long member : memberRepository.findAccountIds(groupId, MemberStatus.JOINED)) {
            notificationService.notify(member, me.id(), NotificationType.GROUP, "GROUP", groupId, text);
        }
        return toResponses(List.of(d), me, false).get(0);
    }

    @Transactional
    public void delete(AuthUser me, Long groupId, Long deadlineId) {
        groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        GroupDeadline d = deadlineRepository.findById(deadlineId)
                .filter(x -> x.getGroupId().equals(groupId))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Hạn chót không tồn tại"));
        deadlineRepository.delete(d);
    }

    private List<DeadlineResponse> toResponses(List<GroupDeadline> rows, AuthUser me, boolean withGroup) {
        if (rows.isEmpty()) return List.of();
        Map<Long, UserCard> cards = userCards.load(rows.stream().map(GroupDeadline::getCreatedBy).collect(Collectors.toSet()));
        Set<Long> groupIds = rows.stream().map(GroupDeadline::getGroupId).collect(Collectors.toSet());
        Map<Long, StudyGroup> groupEntities = groupRepository.findAllById(groupIds).stream()
                .collect(Collectors.toMap(StudyGroup::getId, g -> g));
        Map<Long, GroupRef> groups = !withGroup ? Map.of() : groupEntities.values().stream()
                .collect(Collectors.toMap(StudyGroup::getId,
                        g -> new GroupRef(g.getId(), g.getName(), g.getPrivacy().name(), g.getAvatarUrl())));
        Set<Long> moderated = memberRepository.findByIdAccountIdAndIdGroupIdIn(me.id(), groupIds).stream()
                .filter(m -> m.getStatus() == MemberStatus.JOINED && m.getRole().canModerate())
                .map(m -> m.getId().getGroupId())
                .filter(gid -> groupEntities.containsKey(gid) && groupEntities.get(gid).getStatus() == GroupStatus.ACTIVE)
                .collect(Collectors.toSet());
        return rows.stream().map(d -> new DeadlineResponse(d.getId(), d.getGroupId(), groups.get(d.getGroupId()),
                        d.getTitle(), d.getDescription(), d.getDueAt(),
                        cards.getOrDefault(d.getCreatedBy(), new UserCard(d.getCreatedBy(), "Người dùng", null)),
                        moderated.contains(d.getGroupId())))
                .toList();
    }
}
