package vn.neu.edu.social.group.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupPrivacy;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds one group response or a list of them, in a fixed number of queries. */
@Component
@RequiredArgsConstructor
public class GroupAssembler {

    private final GroupMemberRepository memberRepository;
    private final UserCardMapper userCards;

    public GroupResponse toResponse(StudyGroup group, AuthUser viewer) {
        return toResponses(List.of(group), viewer).get(0);
    }

    public List<GroupResponse> toResponses(List<StudyGroup> groups, AuthUser viewer) {
        if (groups.isEmpty()) return List.of();
        List<Long> ids = groups.stream().map(StudyGroup::getId).toList();

        Map<Long, Long> memberCounts = toMap(memberRepository.countByGroupIds(ids, MemberStatus.JOINED));
        Map<Long, Long> pendingCounts = toMap(memberRepository.countByGroupIds(ids, MemberStatus.PENDING));
        Map<Long, GroupMember> mine = memberRepository.findByIdAccountIdAndIdGroupIdIn(viewer.id(), ids).stream()
                .collect(Collectors.toMap(m -> m.getId().getGroupId(), m -> m));
        Map<Long, Long> ownerIds = memberRepository.findByIdGroupIdInAndRole(ids, GroupRole.OWNER).stream()
                .collect(Collectors.toMap(m -> m.getId().getGroupId(), m -> m.getId().getAccountId()));
        Map<Long, UserCard> owners = userCards.load(ownerIds.values());

        return groups.stream().map(g -> {
            GroupMember m = mine.get(g.getId());
            boolean joined = m != null && m.getStatus() == MemberStatus.JOINED;
            boolean isOwner = joined && m.getRole() == GroupRole.OWNER;
            boolean canViewContent = joined || g.getPrivacy() == GroupPrivacy.PUBLIC
                    || viewer.role() == AccountRole.ADMIN;
            Long ownerId = ownerIds.get(g.getId());       // null if the group has no OWNER row
            return new GroupResponse(
                    g.getId(), g.getName(), g.getDescription(), g.getAvatarUrl(),
                    g.getPrivacy().name(), g.isRequiresApproval(), g.getStatus().name(),
                    g.getCourse() == null ? null
                            : new LookupItem(g.getCourse().getId(), g.getCourse().getCode(), g.getCourse().getName()),
                    g.getMajor() == null ? null
                            : new LookupItem(g.getMajor().getId(), g.getMajor().getCode(), g.getMajor().getName()),
                    g.getCohort(),
                    memberCounts.getOrDefault(g.getId(), 0L),
                    isOwner ? pendingCounts.getOrDefault(g.getId(), 0L) : 0L,
                    ownerId == null ? null : owners.get(ownerId),
                    g.getCreatedAt(),
                    m == null ? "NONE" : m.getStatus().name(),
                    m == null ? null : m.getRole().name(),
                    canViewContent);
        }).toList();
    }

    private Map<Long, Long> toMap(List<IdCount> rows) {
        return rows.stream().collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }
}
