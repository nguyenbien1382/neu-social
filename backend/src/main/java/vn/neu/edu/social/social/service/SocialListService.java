package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.profile.service.ProfileAccessPolicy;
import vn.neu.edu.social.social.dto.PersonSuggestion;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.entity.Follow;
import vn.neu.edu.social.social.entity.Friendship;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.repository.FollowRepository;
import vn.neu.edu.social.social.repository.FriendshipRepository;
import vn.neu.edu.social.social.repository.SuggestionRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Someone else's friends, followers and following, mutual friends, and people suggestions.
 * The lists follow the profile's visibility: if you may not see their full profile, you may not see
 * who they know either. People blocked with the viewer are left out of every list.
 */
@Service
@RequiredArgsConstructor
public class SocialListService {

    private final FriendshipRepository friendshipRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final SuggestionRepository suggestionRepository;
    private final ProfileRepository profileRepository;
    private final ProfileAccessPolicy profileAccess;
    private final UserCardMapper userCards;

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> friendsOf(AuthUser viewer, Long userId, int page, int size) {
        requireListVisible(viewer, userId);
        Page<Friendship> p = friendshipRepository.findFriends(userId, FriendshipStatus.ACCEPTED,
                excludedFor(viewer), PageRequest.of(page, size));
        return userCards.toPage(p,
                f -> f.getSenderId().equals(userId) ? f.getReceiverId() : f.getSenderId(),
                Friendship::getAcceptedAt);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> followersOf(AuthUser viewer, Long userId, int page, int size) {
        requireListVisible(viewer, userId);
        Page<Follow> p = followRepository.findFollowers(userId, excludedFor(viewer), PageRequest.of(page, size));
        return userCards.toPage(p, f -> f.getId().getFollowerId(), Follow::getCreatedAt);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> followingOf(AuthUser viewer, Long userId, int page, int size) {
        requireListVisible(viewer, userId);
        Page<Follow> p = followRepository.findFollowing(userId, excludedFor(viewer), PageRequest.of(page, size));
        return userCards.toPage(p, f -> f.getId().getFollowingId(), Follow::getCreatedAt);
    }

    /** Friends the viewer and this user have in common (not limited by the profile's visibility: they are my friends). */
    @Transactional(readOnly = true)
    public PageResponse<UserListItem> mutualFriends(AuthUser viewer, Long userId, int page, int size) {
        requireExists(viewer, userId);
        if (viewer.id().equals(userId) || blockRepository.existsEitherWay(viewer.id(), userId)) {
            return new PageResponse<>(List.of(), page, size, 0, false);
        }
        long total = friendshipRepository.countMutualFriends(viewer.id(), userId);
        long offset = (long) page * size;
        List<Long> slice = (total == 0 || offset >= total || offset > Integer.MAX_VALUE)
                ? List.of()
                : friendshipRepository.findMutualFriendIdsPage(viewer.id(), userId, size, (int) offset);
        Page<Long> p = new PageImpl<>(slice, PageRequest.of(page, size), total);
        return userCards.toPage(p, id -> id, id -> null);
    }

    public long mutualFriendCount(Long me, Long userId) {
        if (me.equals(userId) || blockRepository.existsEitherWay(me, userId)) return 0;
        return friendshipRepository.countMutualFriends(me, userId);
    }

    // ---------- suggestions ----------

    @Transactional(readOnly = true)
    public List<PersonSuggestion> suggestions(AuthUser me, int limit) {
        List<SuggestionRepository.PersonRow> rows = suggestionRepository.people(me.id(), limit);
        Map<Long, UserCard> cards = userCards.load(rows.stream().map(SuggestionRepository.PersonRow::getId).toList());
        return rows.stream()
                .filter(r -> cards.containsKey(r.getId()))
                .map(r -> new PersonSuggestion(cards.get(r.getId()), r.getMutual(), reason(r)))
                .toList();
    }

    private String reason(SuggestionRepository.PersonRow r) {
        if (r.getMutual() != null && r.getMutual() > 0) return r.getMutual() + " bạn chung";
        if (Boolean.TRUE.equals(r.getSameClass())) return "Cùng lớp";
        if (Boolean.TRUE.equals(r.getSameMajor())) return "Cùng chuyên ngành";
        if (Boolean.TRUE.equals(r.getSameCohort())) return "Cùng khóa";
        return "Thành viên mới";
    }

    // ---------- helpers ----------

    private Profile requireExists(AuthUser viewer, Long userId) {
        Profile p = profileRepository.findDetailById(userId).orElseThrow(this::notFound);
        if (profileAccess.isHidden(viewer, p)) throw notFound();
        return p;
    }

    private void requireListVisible(AuthUser viewer, Long userId) {
        Profile p = requireExists(viewer, userId);
        if (!profileAccess.canViewFull(viewer, p)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Người dùng này đã giới hạn quyền xem danh sách");
        }
    }

    private List<Long> excludedFor(AuthUser viewer) {
        if (viewer.role() == AccountRole.ADMIN) return List.of(-1L);
        List<Long> blocked = blockRepository.findIdsBlockedWith(viewer.id());
        return blocked.isEmpty() ? List.of(-1L) : blocked;
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
    }
}
