package vn.neu.edu.social.group.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.dto.GroupMemberItem;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupMemberId;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MembershipService {

    private final GroupMemberRepository memberRepository;
    private final GroupService groupService;
    private final GroupAssembler assembler;
    private final SocialGuard socialGuard;
    private final UserCardMapper userCards;
    private final NotificationService notificationService;

    // ---------- A1: join ----------

    @Transactional
    public GroupResponse join(AuthUser me, Long groupId) {
        socialGuard.requireActive(me.id());
        StudyGroup group = groupService.requireActive(groupId);

        GroupMemberId id = new GroupMemberId(groupId, me.id());
        memberRepository.findById(id).ifPresent(m -> {
            throw new AppException(HttpStatus.CONFLICT, m.getStatus() == MemberStatus.JOINED
                    ? "Bạn đã là thành viên của nhóm"
                    : "Bạn đã gửi yêu cầu tham gia, vui lòng chờ quản trị nhóm duyệt");
        });

        MemberStatus status = group.isRequiresApproval() ? MemberStatus.PENDING : MemberStatus.JOINED;
        memberRepository.save(new GroupMember(id, GroupRole.MEMBER, status));

        if (status == MemberStatus.PENDING) {
            notificationService.notify(ownerOf(groupId), me.id(), NotificationType.GROUP, "GROUP", groupId,
                    "muốn tham gia nhóm \"" + group.getName() + "\"");
        }
        return assembler.toResponse(group, me);
    }

    // ---------- A3: leave or cancel a request ----------

    @Transactional
    public void leave(AuthUser me, Long groupId) {
        GroupMember m = memberRepository.findById(new GroupMemberId(groupId, me.id()))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Bạn không ở trong nhóm này"));
        if (m.getRole() == GroupRole.OWNER) {
            throw new AppException(HttpStatus.BAD_REQUEST,
                    "Quản trị nhóm cần chuyển quyền quản trị cho thành viên khác trước khi rời nhóm");
        }
        boolean wasPending = m.getStatus() == MemberStatus.PENDING;
        memberRepository.delete(m);
        if (wasPending) {
            notificationService.remove(ownerOf(groupId), me.id(), NotificationType.GROUP, "GROUP", groupId);
        }
    }

    // ---------- A2: approve or reject ----------

    @Transactional
    public void approve(AuthUser me, Long groupId, Long accountId) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireOwner(me, groupId);
        GroupMember m = pending(groupId, accountId);
        m.setStatus(MemberStatus.JOINED);
        m.setJoinedAt(LocalDateTime.now());
        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                "đã duyệt yêu cầu tham gia nhóm \"" + group.getName() + "\" của bạn");
    }

    @Transactional
    public void reject(AuthUser me, Long groupId, Long accountId) {
        groupService.requireActive(groupId);
        groupService.requireOwner(me, groupId);
        memberRepository.delete(pending(groupId, accountId));
    }

    // ---------- A4: remove a member, transfer ownership ----------

    @Transactional
    public void removeMember(AuthUser me, Long groupId, Long accountId) {
        groupService.requireActive(groupId);
        groupService.requireOwner(me, groupId);
        if (me.id().equals(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn không thể tự xóa mình khỏi nhóm");
        }
        memberRepository.delete(joined(groupId, accountId));
    }

    @Transactional
    public void transferOwnership(AuthUser me, Long groupId, Long accountId) {
        StudyGroup group = groupService.requireActive(groupId);
        groupService.requireOwner(me, groupId);
        if (me.id().equals(accountId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn đang là quản trị nhóm");
        }
        GroupMember current = joined(groupId, me.id());
        GroupMember next = joined(groupId, accountId);

        // The unique index allows only one OWNER, so demote first and write it to the database
        current.setRole(GroupRole.MEMBER);
        memberRepository.saveAndFlush(current);
        next.setRole(GroupRole.OWNER);

        notificationService.notify(accountId, me.id(), NotificationType.GROUP, "GROUP", groupId,
                "đã chuyển quyền quản trị nhóm \"" + group.getName() + "\" cho bạn");
    }

    // ---------- lists ----------

    @Transactional(readOnly = true)
    public PageResponse<GroupMemberItem> members(AuthUser me, Long groupId, int page, int size) {
        groupService.requireContentAccess(me, groupId);
        Page<GroupMember> p = memberRepository.findByIdGroupIdAndStatus(groupId, MemberStatus.JOINED,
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
        groupService.requireOwner(me, groupId);
        Page<GroupMember> p = memberRepository.findByIdGroupIdAndStatus(groupId, MemberStatus.PENDING,
                PageRequest.of(page, size, Sort.by("joinedAt").descending()));
        return userCards.toPage(p, m -> m.getId().getAccountId(), GroupMember::getJoinedAt);
    }

    // ---------- helpers ----------

    private Long ownerOf(Long groupId) {
        return memberRepository.findAccountIdByGroupAndRole(groupId, GroupRole.OWNER)
                .orElseThrow(() -> new AppException(HttpStatus.CONFLICT, "Nhóm chưa có quản trị viên"));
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
