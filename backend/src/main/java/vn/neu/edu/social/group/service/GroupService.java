package vn.neu.edu.social.group.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.dto.GroupDocumentItem;
import vn.neu.edu.social.group.dto.GroupDocumentRow;
import vn.neu.edu.social.group.dto.GroupRequest;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupMemberId;
import vn.neu.edu.social.group.entity.GroupPrivacy;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupInviteRepository;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.profile.repository.MajorRepository;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GroupService {

    private final StudyGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupInviteRepository inviteRepository;
    private final CourseRepository courseRepository;
    private final MajorRepository majorRepository;
    private final PostRepository postRepository;
    private final FileStorageService fileStorageService;
    private final GroupAccessService groupAccess;
    private final GroupAssembler assembler;
    private final SocialGuard socialGuard;
    private final UserCardMapper userCards;
    private final NotificationService notificationService;
    private final BlockRepository blockRepository;
    private final CommentRepository commentRepository;
    private final AccountRepository accountRepository;

    // ---------- UC04 main flow: create (steps 4–8) ----------

    @Transactional
    public GroupResponse create(AuthUser me, GroupRequest req) {
        socialGuard.requireActive(me.id());
        StudyGroup group = new StudyGroup();
        group.setCreatedBy(me.id());
        apply(group, req, me.id());                      // step 5: validate
        groupRepository.save(group);                     // step 6: create, step 7: it is searchable now

        memberRepository.save(new GroupMember(           // step 6: the creator becomes quản trị nhóm
                new GroupMemberId(group.getId(), me.id()), GroupRole.OWNER, MemberStatus.JOINED));

        return assembler.toResponse(group, me);          // step 8: the frontend opens the group page
    }

    // ---------- A4: manage ----------

    @Transactional
    public GroupResponse update(AuthUser me, Long groupId, GroupRequest req) {
        StudyGroup group = requireActive(groupId);
        requireOwner(me, groupId);
        boolean neededApproval = group.isRequiresApproval();
        apply(group, req, me.id());
        if (neededApproval && !group.isRequiresApproval()) {
            approveAllPending(group, me.id());           // decision 8
        }
        return assembler.toResponse(group, me);
    }

    @Transactional
    public void delete(AuthUser me, Long groupId) {
        StudyGroup group = requireActive(groupId);
        requireOwner(me, groupId);
        String oldAvatar = group.getAvatarUrl();
        group.setStatus(GroupStatus.DELETED);            // decision 6
        group.setAvatarUrl(null);
        if (oldAvatar != null) {
            fileStorageService.unpublishAvatar(oldAvatar);
        }
        inviteRepository.deleteByGroupId(groupId);
        // The group page and every post/comment in it are gone for good (a locked group can come back, so not then)
        notificationService.forgetTargets("GROUP", List.of(groupId));
        List<Long> postIds = postRepository.findIdsByGroupId(groupId);
        postRepository.softDeleteByGroupId(groupId);
        notificationService.forgetTargets("POST", postIds);
        if (!postIds.isEmpty()) {
            List<Long> commentIds = commentRepository.findIdsByPostIdIn(postIds);
            commentRepository.softDeleteByPostIdIn(postIds);
            notificationService.forgetTargets("COMMENT", commentIds);
        }
    }

    // ---------- viewing and finding ----------

    @Transactional(readOnly = true)
    public GroupResponse get(AuthUser me, Long groupId) {
        boolean admin = me.role() == AccountRole.ADMIN;
        StudyGroup group = groupRepository.findById(groupId)
                .filter(g -> g.getStatus() == GroupStatus.ACTIVE || (admin && g.getStatus() == GroupStatus.LOCKED))
                .orElseThrow(this::notFound);
        return assembler.toResponse(group, me);
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupResponse> discover(AuthUser me, String q, Long courseId, Long majorId,
                                                Short cohort, int page, int size) {
        String pattern = "%" + escapeLike(q == null ? "" : q.trim().toLowerCase()) + "%";
        Page<StudyGroup> p = groupRepository.discover(GroupStatus.ACTIVE, pattern, courseId, majorId, cohort,
                PageRequest.of(page, size));
        return PageResponse.of(p, assembler.toResponses(p.getContent(), me));
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupResponse> mine(AuthUser me, MemberStatus status, int page, int size) {
        Page<StudyGroup> p = groupRepository.findMine(me.id(), status, GroupStatus.ACTIVE, PageRequest.of(page, size));
        return PageResponse.of(p, assembler.toResponses(p.getContent(), me));
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupDocumentItem> documents(AuthUser me, Long groupId, int page, int size) {
        requireContentAccess(me, groupId);
        List<Long> blocked = blockRepository.findIdsBlockedWith(me.id());
        Page<GroupDocumentRow> p = postRepository.findGroupDocuments(groupId, PostStatus.VISIBLE,
                FileType.DOCUMENT, blocked.isEmpty() ? List.of(-1L) : blocked,   // NOT IN () needs one id
                AccountStatus.ACTIVE, PageRequest.of(page, size));
        Map<Long, UserCard> uploaders = userCards.load(
                p.stream().map(GroupDocumentRow::authorId).collect(Collectors.toSet()));
        List<GroupDocumentItem> items = p.stream()
                .filter(r -> r.anonymous() || uploaders.containsKey(r.authorId()))
                .map(r -> new GroupDocumentItem(r.fileId(), r.originalName(), r.size(), r.postId(),
                        r.anonymous() ? UserCard.ANONYMOUS : uploaders.get(r.authorId()),
                        r.anonymous(), r.postedAt()))
                .toList();
        return PageResponse.of(p, items);
    }

    // ---------- helpers (also used by MembershipService) ----------

    public StudyGroup requireActive(Long groupId) {
        return groupRepository.findById(groupId)
                .filter(g -> g.getStatus() == GroupStatus.ACTIVE)
                .orElseThrow(this::notFound);
    }

    public void requireOwner(AuthUser me, Long groupId) {
        if (!groupAccess.isOwner(me.id(), groupId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ quản trị nhóm mới thực hiện được thao tác này");
        }
    }

    public boolean isOwner(AuthUser me, Long groupId) {
        return groupAccess.isOwner(me.id(), groupId);
    }

    /** The owner or a moderator. */
    public void requireModerator(AuthUser me, Long groupId) {
        if (!groupAccess.isModerator(me.id(), groupId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Chỉ quản trị viên hoặc người kiểm duyệt nhóm mới thực hiện được thao tác này");
        }
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> suggested(AuthUser me, int limit) {
        List<Long> ids = groupRepository.suggest(me.id(), limit);
        Map<Long, StudyGroup> byId = groupRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(StudyGroup::getId, g -> g));
        return assembler.toResponses(ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList(), me);
    }

    public void requireContentAccess(AuthUser me, Long groupId) {
        boolean admin = me.role() == AccountRole.ADMIN;
        groupRepository.findById(groupId)
                .filter(g -> g.getStatus() == GroupStatus.ACTIVE || (admin && g.getStatus() == GroupStatus.LOCKED))
                .orElseThrow(this::notFound);
        if (!admin && !groupAccess.canViewGroupContent(me.id(), groupId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Bạn cần tham gia nhóm để xem nội dung này");
        }
    }

    private void apply(StudyGroup group, GroupRequest req, Long me) {
        String name = req.name().trim();
        if (name.length() < 3) {
            throw bad("Tên nhóm phải có ít nhất 3 ký tự");
        }
        group.setName(name);
        group.setDescription(req.description() == null || req.description().isBlank()
                ? null : req.description().trim());
        group.setCourse(req.courseId() == null ? null
                : courseRepository.findById(req.courseId()).orElseThrow(() -> bad("Học phần không tồn tại")));
        group.setMajor(req.majorId() == null ? null
                : majorRepository.findById(req.majorId()).orElseThrow(() -> bad("Chuyên ngành không tồn tại")));
        group.setCohort(req.cohort());
        group.setPrivacy(req.privacy());
        group.setRequiresApproval(req.privacy() == GroupPrivacy.PRIVATE || req.requiresApproval());   // decision 1
        if (req.avatarFileId() != null) {
            String oldAvatar = group.getAvatarUrl();
            String nextAvatar = fileStorageService.publishAvatar(req.avatarFileId(), me);
            group.setAvatarUrl(nextAvatar);
            if (oldAvatar != null && !oldAvatar.equals(nextAvatar)) {
                fileStorageService.unpublishAvatar(oldAvatar);
            }
        }
    }

    private void approveAllPending(StudyGroup group, Long ownerId) {
        List<GroupMember> pending = memberRepository.findByIdGroupIdAndStatus(group.getId(), MemberStatus.PENDING);
        if (pending.isEmpty()) return;
        java.util.Set<Long> active = new java.util.HashSet<>(accountRepository.findIdsByIdInAndStatus(
                pending.stream().map(m -> m.getId().getAccountId()).toList(), AccountStatus.ACTIVE));
        for (GroupMember m : pending) {
            Long memberId = m.getId().getAccountId();
            if (!active.contains(memberId)) {
                memberRepository.delete(m);
                continue;
            }
            m.setStatus(MemberStatus.JOINED);
            m.setJoinedAt(LocalDateTime.now());
            inviteRepository.deleteIfExists(new vn.neu.edu.social.group.entity.GroupInvite.Id(group.getId(), memberId));
            notificationService.notify(memberId, ownerId, NotificationType.GROUP, "GROUP",
                    group.getId(), "đã duyệt yêu cầu tham gia nhóm \"" + group.getName() + "\" của bạn");
        }
    }

    private String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Nhóm không tồn tại");
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
