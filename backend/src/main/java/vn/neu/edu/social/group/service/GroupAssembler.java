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

import vn.neu.edu.social.group.entity.GroupInvite;
import vn.neu.edu.social.group.repository.GroupInviteRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Builds one group response or a list of them, in a fixed number of queries. */
@Component
@RequiredArgsConstructor
public class GroupAssembler {

    private final GroupMemberRepository memberRepository;
    private final UserCardMapper userCards;
    private final GroupInviteRepository inviteRepository;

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
        Map<Long, GroupInvite> invites = inviteRepository.findByIdInviteeIdAndIdGroupIdIn(viewer.id(), ids).stream()
                .collect(Collectors.toMap(i -> i.getId().getGroupId(), i -> i));
        Set<Long> cardIds = new HashSet<>(ownerIds.values());
        invites.values().forEach(i -> cardIds.add(i.getInviterId()));
        Map<Long, UserCard> owners = userCards.load(cardIds);

        return groups.stream().map(g -> {
            GroupMember m = mine.get(g.getId());
            boolean joined = m != null && m.getStatus() == MemberStatus.JOINED;
            boolean moderator = joined && m.getRole().canModerate();
            boolean canViewContent = joined || g.getPrivacy() == GroupPrivacy.PUBLIC
                    || viewer.role() == AccountRole.ADMIN;
            Long ownerId = ownerIds.get(g.getId());       // null if the group has no OWNER row
            GroupInvite invite = m == null ? invites.get(g.getId()) : null;
            return new GroupResponse(
                    g.getId(), g.getName(), g.getDescription(), g.getAvatarUrl(),
                    g.getPrivacy().name(), g.isRequiresApproval(), g.getStatus().name(),
                    g.getCourse() == null ? null
                            : new LookupItem(g.getCourse().getId(), g.getCourse().getCode(), g.getCourse().getName()),
                    g.getMajor() == null ? null
                            : new LookupItem(g.getMajor().getId(), g.getMajor().getCode(), g.getMajor().getName()),
                    g.getCohort(),
                    memberCounts.getOrDefault(g.getId(), 0L),
                    moderator ? pendingCounts.getOrDefault(g.getId(), 0L) : 0L,
                    ownerId == null ? null : owners.getOrDefault(ownerId, new UserCard(ownerId, "Người dùng", null)),
                    g.getCreatedAt(),
                    m != null ? m.getStatus().name() : invite != null ? "INVITED" : "NONE",
                    joined ? m.getRole().name() : null,
                    canViewContent,
                    moderator,
                    invite == null ? null : owners.getOrDefault(
                            invite.getInviterId(), new UserCard(invite.getInviterId(), "Người dùng", null)));
        }).toList();
    }

    private Map<Long, Long> toMap(List<IdCount> rows) {
        return rows.stream().collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }
}
