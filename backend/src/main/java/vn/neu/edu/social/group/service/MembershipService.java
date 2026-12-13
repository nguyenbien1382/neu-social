package vn.neu.edu.social.group.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.dto.GroupInviteItem;
import vn.neu.edu.social.group.dto.GroupMemberItem;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.dto.InviteCandidate;
import vn.neu.edu.social.group.entity.GroupBan;
import vn.neu.edu.social.group.entity.GroupInvite;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupMemberId;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupBanRepository;
import vn.neu.edu.social.group.repository.GroupInviteRepository;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.FriendshipRepository;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MembershipService {

    /** Who handles join requests and is told about them. */
    private static final EnumSet<GroupRole> MODERATORS = EnumSet.of(GroupRole.OWNER, GroupRole.MODERATOR);
    private static final int MAX_INVITES = 50;

    private final GroupMemberRepository memberRepository;
    private final GroupInviteRepository inviteRepository;
    private final GroupBanRepository banRepository;
    private final StudyGroupRepository groupRepository;
    private final FriendshipRepository friendshipRepository;
    private final GroupService groupService;
    private final GroupAssembler assembler;
    private final SocialGuard socialGuard;
    private final UserCardMapper userCards;
    private final NotificationService notificationService;
    private final AccountRepository accountRepository;

    // ---------- A1: join ----------

    @Transactional
    public GroupResponse join(AuthUser me, Long groupId) {
        socialGuard.requireActive(me.id());
        StudyGroup group = groupService.requireActive(groupId);
        memberRepository.lockMember(groupId, me.id());
        requireNotBanned(groupId, me.id());

        // An invitation from an active owner or moderator lets me in without a request
        GroupInvite invite = inviteRepository.findById(new GroupInvite.Id(groupId, me.id())).orElse(null);
        boolean invitedByModerator = invite != null
                && socialGuard.isActive(invite.getInviterId())
                && memberRepository.findById(new GroupMemberId(groupId, invite.getInviterId()))
                        .filter(m -> m.getStatus() == MemberStatus.JOINED && m.getRole().canModerate()).isPresent();

        GroupMemberId id = new GroupMemberId(groupId, me.id());
        GroupMember existing = memberRepository.findById(id).orElse(null);
        if (existing != null) {
            if (existing.getStatus() == MemberStatus.JOINED) {
                throw new AppException(HttpStatus.CONFLICT, "Bạn đã là thành viên của nhóm");
            }
            if (!group.isRequiresApproval() || invitedByModerator) {
                if (invite != null) inviteRepository.delete(invite);
                existing.setStatus(MemberStatus.JOINED);
                existing.setJoinedAt(LocalDateTime.now());
                return assembler.toResponse(group, me);
            }
            throw new AppException(HttpStatus.CONFLICT,
                    "Bạn đã gửi yêu cầu tham gia, vui lòng chờ quản trị nhóm duyệt");
        }

        if (invite != null) inviteRepository.delete(invite);

        MemberStatus status = group.isRequiresApproval() && !invitedByModerator ? MemberStatus.PENDING : MemberStatus.JOINED;
        memberRepository.save(new GroupMember(id, GroupRole.MEMBER, status));

        if (status == MemberStatus.PENDING) {
            for (Long moderator : moderatorsOf(groupId)) {
                notificationService.notify(moderator, me.id(), NotificationType.GROUP, "GROUP", groupId,
                        "muốn tham gia nhóm \"" + group.getName() + "\"");
            }
        }
        return assembler.toResponse(group, me);
    }

    // ---------- A3: leave or cancel a request ----------

    @Transactional
    public void leave(AuthUser me, Long groupId) {
        memberRepository.lockMember(groupId, me.id());
        GroupMember m = memberRepository.findById(new GroupMemberId(groupId, me.id()))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Bạn không ở trong nhóm này"));
        if (m.getRole() == GroupRole.OWNER) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Quản trị nhóm cần chuyển quyền quản trị cho thành viên khác trước khi rời nhóm");
        }
        boolean wasPending = m.getStatus() == MemberStatus.PENDING;
        memberRepository.delete(m);
        inviteRepository.deleteByGroupIdAndInviterId(groupId, me.id());
        if (wasPending) {
            for (Long moderator : memberRepository.findAccountIdsByRoles(groupId, MemberStatus.JOINED, MODERATORS)) {
                notificationService.removeGroupJoinRequest(moderator, me.id(), groupId);
            }
        }
    }

    // ---------- A2: approve or reject (owner and moderators) ----------

    @Transactional
    public void approve(AuthUser me, Long groupId, Long accountId) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        memberRepository.lockMember(groupId, accountId);
        requireNotBanned(groupId, accountId);
        GroupMember m = pending(groupId, accountId);
        if (!socialGuard.isActive(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Tài khoản này hiện không hoạt động");
        }
        m.setStatus(MemberStatus.JOINED);
        m.setJoinedAt(LocalDateTime.now());
        inviteRepository.deleteIfExists(new GroupInvite.Id(groupId, accountId));
        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                "đã duyệt yêu cầu tham gia nhóm \"" + group.getName() + "\" của bạn");
    }

    @Transactional
    public void reject(AuthUser me, Long groupId, Long accountId) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        memberRepository.lockMember(groupId, accountId);
        memberRepository.delete(pending(groupId, accountId));
        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                "đã từ chối yêu cầu tham gia nhóm \"" + group.getName() + "\" của bạn");
    }

    // ---------- A4: remove, ban, roles, transfer ----------

    /**
     * The owner can remove anyone but themselves; a moderator only plain members. ban = they cannot come
     * back (join, request or be invited) until unbanned.
     */
    @Transactional
    public void removeMember(AuthUser me, Long groupId, Long accountId, boolean ban, String reason) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        if (me.id().equals(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn không thể tự xóa mình khỏi nhóm");
        }
        memberRepository.lockMember(groupId, accountId);
        GroupMember target = joined(groupId, accountId);
        requireOutranks(me, groupId, target);
        memberRepository.delete(target);
        inviteRepository.deleteByGroupIdAndInviterId(groupId, accountId);
        if (ban) {
            inviteRepository.deleteIfExists(new GroupInvite.Id(groupId, accountId));
            saveBan(groupId, accountId, me.id(), reason);
        }
        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                ban ? "đã xóa và chặn bạn khỏi nhóm \"" + group.getName() + "\""
                    : "đã xóa bạn khỏi nhóm \"" + group.getName() + "\"");
    }

    /** Ban someone who is not (or no longer) in the group; a member is removed first. */
    @Transactional
    public void ban(AuthUser me, Long groupId, Long accountId, String reason) {
        groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        if (me.id().equals(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn không thể tự chặn mình");
        }
        if (!accountRepository.existsById(accountId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        memberRepository.lockMember(groupId, accountId);
        memberRepository.findById(new GroupMemberId(groupId, accountId)).ifPresent(m -> {
            requireOutranks(me, groupId, m);
            memberRepository.delete(m);
        });
        inviteRepository.deleteByGroupIdAndInviterId(groupId, accountId);
        inviteRepository.deleteIfExists(new GroupInvite.Id(groupId, accountId));
        saveBan(groupId, accountId, me.id(), reason);
    }

    @Transactional
    public void unban(AuthUser me, Long groupId, Long accountId) {
        groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        memberRepository.lockMember(groupId, accountId);
        banRepository.deleteIfExists(new GroupMemberId(groupId, accountId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> bans(AuthUser me, Long groupId, int page, int size) {
        groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        Page<GroupBan> p = banRepository.findByIdGroupIdOrderByCreatedAtDesc(groupId, PageRequest.of(page, size));
        return userCards.toPageIncludingLocked(p, b -> b.getId().getAccountId(), GroupBan::getCreatedAt);
    }

    /** The owner makes a member a moderator, or a moderator a member again. */
    @Transactional
    public void setRole(AuthUser me, Long groupId, Long accountId, GroupRole role) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireOwner(me, groupId);
        if (role == GroupRole.OWNER) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Hãy dùng chức năng chuyển quyền quản trị");
        }
        memberRepository.lockMember(groupId, accountId);
        GroupMember target = joined(groupId, accountId);
        if (target.getRole() == GroupRole.OWNER) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể đổi vai trò của quản trị nhóm");
        }
        if (role == GroupRole.MODERATOR && !socialGuard.isActive(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể chọn tài khoản không hoạt động làm người kiểm duyệt");
        }
        if (target.getRole() == role) return;
        target.setRole(role);
        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                role == GroupRole.MODERATOR
                        ? "đã chọn bạn làm người kiểm duyệt nhóm \"" + group.getName() + "\""
                        : "đã thôi chọn bạn làm người kiểm duyệt nhóm \"" + group.getName() + "\"");
    }

    @Transactional
    public void transferOwnership(AuthUser me, Long groupId, Long accountId) {
        if (me.id().equals(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn đang là quản trị nhóm");
        }
        // Lock both memberships in ascending accountId order before loading entities into L1
        memberRepository.lockMember(groupId, Math.min(me.id(), accountId));
        memberRepository.lockMember(groupId, Math.max(me.id(), accountId));
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireOwner(me, groupId);
        if (!socialGuard.isActive(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể chuyển quyền cho tài khoản không hoạt động");
        }
        GroupMember current = joined(groupId, me.id());
        GroupMember next = joined(groupId, accountId);

        // The unique index allows only one OWNER, so demote first and write it to the database.
        // The previous owner stays on as a moderator.
        current.setRole(GroupRole.MODERATOR);
        memberRepository.saveAndFlush(current);
        next.setRole(GroupRole.OWNER);

        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                "đã chuyển quyền quản trị nhóm \"" + group.getName() + "\" cho bạn");
    }

    // ---------- invitations ----------

    /**
     * A joined member invites some of their friends. People already in the group (or asking to join),
     * already invited, banned, or not friends are skipped. A moderator/owner may upgrade an existing
     * plain-member invitation so acceptance bypasses approval. Returns how many were invited.
     */
    @Transactional
    public int invite(AuthUser me, Long groupId, List<Long> accountIds) {
        socialGuard.requireActive(me.id());
        StudyGroup group = groupService.requireActive(groupId);
        GroupMember inviter = memberRepository.findById(new GroupMemberId(groupId, me.id()))
                .filter(m -> m.getStatus() == MemberStatus.JOINED)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để mời bạn bè"));
        boolean inviterIsMod = inviter.getRole().canModerate();

        Set<Long> wanted = new LinkedHashSet<>(accountIds);
        wanted.remove(me.id());
        if (wanted.size() > MAX_INVITES) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mỗi lần mời tối đa " + MAX_INVITES + " người");
        }
        // Acquire locks in ascending accountId order to avoid deadlocks across concurrent batches
        for (Long id : new TreeSet<>(wanted)) {
            memberRepository.lockMember(groupId, id);
        }
        Map<Long, String> status = candidateStatus(me.id(), groupId, wanted);
        Set<Long> friends = wanted.isEmpty() ? Set.of()
                : Set.copyOf(friendshipRepository.findFriendIds(me.id(), FriendshipStatus.ACCEPTED));
        Set<Long> active = wanted.isEmpty() ? Set.of()
                : Set.copyOf(accountRepository.findIdsByIdInAndStatus(wanted, AccountStatus.ACTIVE));
        Map<Long, GroupInvite> existingInvites = inviterIsMod && !wanted.isEmpty()
                ? inviteRepository.findByIdGroupIdAndIdInviteeIdIn(groupId, wanted).stream()
                        .collect(Collectors.toMap(i -> i.getId().getInviteeId(), Function.identity()))
                : Map.of();
        Set<Long> modIds = inviterIsMod
                ? Set.copyOf(memberRepository.findAccountIdsByRoles(groupId, MemberStatus.JOINED, MODERATORS))
                : Set.of();

        int invited = 0;
        for (Long id : wanted) {
            String st = status.get(id);
            if ("CAN_INVITE".equals(st)) {
                if (inviteRepository.insertIgnore(groupId, id, me.id()) > 0) {
                    notificationService.notify(id, me.id(), NotificationType.GROUP, "GROUP", groupId,
                            "đã mời bạn tham gia nhóm \"" + group.getName() + "\"");
                    invited++;
                }
            } else if (inviterIsMod && "INVITED".equals(st) && friends.contains(id) && active.contains(id)) {
                GroupInvite prev = existingInvites.get(id);
                if (prev != null && !modIds.contains(prev.getInviterId())) {
                    prev.setInviterId(me.id());
                    notificationService.notify(id, me.id(), NotificationType.GROUP, "GROUP", groupId,
                            "đã mời bạn tham gia nhóm \"" + group.getName() + "\"");
                    invited++;
                }
            }
        }
        return invited;
    }

    /** My friends, each with whether I can invite them to this group (for the "Mời bạn bè" dialog). */
    @Transactional(readOnly = true)
    public List<InviteCandidate> inviteCandidates(AuthUser me, Long groupId) {
        groupService.requireActive(groupId);
        boolean joined = memberRepository.findById(new GroupMemberId(groupId, me.id()))
                .map(m -> m.getStatus() == MemberStatus.JOINED).orElse(false);
        if (!joined) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần là thành viên của nhóm để mời bạn bè");
        }
        List<Long> friends = friendshipRepository.findFriendIds(me.id(), FriendshipStatus.ACCEPTED);
        Map<Long, UserCard> cards = userCards.load(friends);
        Map<Long, String> status = candidateStatus(me.id(), groupId, cards.keySet());
        return cards.values().stream()
                .sorted(java.util.Comparator.comparing(UserCard::fullName))
                .map(c -> new InviteCandidate(c, status.get(c.id())))
                .toList();
    }

    /** MEMBER, PENDING (asked to join), INVITED, BANNED, NOT_FRIEND or CAN_INVITE, per account. */
    private Map<Long, String> candidateStatus(Long me, Long groupId, Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<Long, MemberStatus> members = memberRepository.findAllById(ids.stream()
                        .map(id -> new GroupMemberId(groupId, id)).toList()).stream()
                .collect(Collectors.toMap(m -> m.getId().getAccountId(), GroupMember::getStatus));
        Set<Long> invited = inviteRepository.findByIdGroupIdAndIdInviteeIdIn(groupId, ids).stream()
                .map(i -> i.getId().getInviteeId()).collect(Collectors.toSet());
        Set<Long> banned = banRepository.findByIdGroupIdAndIdAccountIdIn(groupId, ids).stream()
                .map(b -> b.getId().getAccountId()).collect(Collectors.toSet());
        Set<Long> friends = Set.copyOf(friendshipRepository.findFriendIds(me, FriendshipStatus.ACCEPTED));
        Set<Long> active = Set.copyOf(accountRepository.findIdsByIdInAndStatus(ids, AccountStatus.ACTIVE));
        return ids.stream().collect(Collectors.toMap(Function.identity(), id ->
                members.get(id) == MemberStatus.JOINED ? "MEMBER"
                        : members.get(id) == MemberStatus.PENDING ? "PENDING"
                        : banned.contains(id) ? "BANNED"
                        : invited.contains(id) ? "INVITED"
                        : !friends.contains(id) || !active.contains(id) ? "NOT_FRIEND"
                        : "CAN_INVITE"));
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupInviteItem> myInvites(AuthUser me, int page, int size) {
        Page<GroupInvite> p = inviteRepository.findMine(me.id(), GroupStatus.ACTIVE, PageRequest.of(page, size));
        Map<Long, StudyGroup> groups = groupRepository.findAllById(p.stream().map(i -> i.getId().getGroupId()).toList())
                .stream().collect(Collectors.toMap(StudyGroup::getId, g -> g));
        List<GroupResponse> responses = assembler.toResponses(p.stream()
                .map(i -> groups.get(i.getId().getGroupId()))
                .filter(java.util.Objects::nonNull)
                .toList(), me);
        Map<Long, GroupResponse> byId = responses.stream().collect(Collectors.toMap(GroupResponse::id, r -> r));
        List<GroupInviteItem> items = p.stream()
                .filter(i -> byId.containsKey(i.getId().getGroupId()))
                .map(i -> new GroupInviteItem(byId.get(i.getId().getGroupId()), i.getCreatedAt()))
                .toList();
        return PageResponse.of(p, items);
    }

    /** Accepting an invitation is joining (no request needed when a moderator invited me). */
    @Transactional
    public GroupResponse acceptInvite(AuthUser me, Long groupId) {
        if (!inviteRepository.existsById(new GroupInvite.Id(groupId, me.id()))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Lời mời không tồn tại hoặc đã được xử lý");
        }
        return join(me, groupId);
    }

    @Transactional
    public void declineInvite(AuthUser me, Long groupId) {
        inviteRepository.deleteIfExists(new GroupInvite.Id(groupId, me.id()));
    }

    // ---------- lists ----------

    @Transactional(readOnly = true)
    public PageResponse<GroupMemberItem> members(AuthUser me, Long groupId, int page, int size) {
        groupService.requireContentAccess(me, groupId);
        Page<GroupMember> p = memberRepository.findActiveByGroupIdAndStatus(groupId, MemberStatus.JOINED,
                PageRequest.of(page, size, Sort.by("joinedAt").ascending()));
        Map<Long, UserCard> cards = userCards.load(p.stream().map(m -> m.getId().getAccountId()).toList());
        List<GroupMemberItem> items = p.stream()
                .filter(m -> cards.containsKey(m.getId().getAccountId()))
                .map(m -> new GroupMemberItem(cards.get(m.getId().getAccountId()), m.getRole().name(), m.getJoinedAt()))
                .toList();
        return PageResponse.of(p, items);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> requests(AuthUser me, Long groupId, int page, int size) {
        groupService.requireActive(groupId);
        groupService.requireModerator(me, groupId);
        Page<GroupMember> p = memberRepository.findActiveByGroupIdAndStatus(groupId, MemberStatus.PENDING,
                PageRequest.of(page, size, Sort.by("joinedAt").descending()));
        return userCards.toPage(p, m -> m.getId().getAccountId(), GroupMember::getJoinedAt);
    }

    // ---------- helpers ----------

    private List<Long> moderatorsOf(Long groupId) {
        List<Long> ids = memberRepository.findAccountIdsByRoles(groupId, MemberStatus.JOINED, MODERATORS);
        if (ids.isEmpty()) {
            throw new AppException(HttpStatus.CONFLICT, "Nhóm chưa có quản trị viên");
        }
        return ids;
    }

    private void requireNotBanned(Long groupId, Long accountId) {
        if (banRepository.existsById(new GroupMemberId(groupId, accountId))) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn không thể tham gia nhóm này");
        }
    }

    /** A moderator may act on plain members only; nobody may act on the owner. */
    private void requireOutranks(AuthUser me, Long groupId, GroupMember target) {
        if (target.getRole() == GroupRole.OWNER) {
            throw new AppException(HttpStatus.FORBIDDEN, "Không thể xóa quản trị nhóm");
        }
        if (target.getRole() == GroupRole.MODERATOR && !groupService.isOwner(me, groupId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ quản trị nhóm mới xóa được người kiểm duyệt");
        }
    }

    private void saveBan(Long groupId, Long accountId, Long bannedBy, String reason) {
        GroupMemberId id = new GroupMemberId(groupId, accountId);
        if (!banRepository.existsById(id)) {
            String clean = reason == null || reason.isBlank() ? null : reason.trim();
            if (clean != null && clean.length() > 500) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Lý do không được vượt quá 500 ký tự");
            }
            banRepository.save(new GroupBan(groupId, accountId, bannedBy, clean));
        }
    }

    private GroupMember pending(Long groupId, Long accountId) {
        return memberRepository.findById(new GroupMemberId(groupId, accountId))
                .filter(m -> m.getStatus() == MemberStatus.PENDING)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Yêu cầu không tồn tại hoặc đã được xử lý"));
    }

    private GroupMember joined(Long groupId, Long accountId) {
        return memberRepository.findById(new GroupMemberId(groupId, accountId))
                .filter(m -> m.getStatus() == MemberStatus.JOINED)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Người này không phải thành viên của nhóm"));
    }
}
