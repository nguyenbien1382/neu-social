package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.Account;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.social.dto.RelationshipResponse;
import vn.neu.edu.social.social.dto.RelationshipStatus;
import vn.neu.edu.social.social.entity.FollowId;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.FollowRepository;
import vn.neu.edu.social.social.repository.FriendshipRepository;

@Service
@RequiredArgsConstructor
public class RelationshipService {

    private final AccountRepository accountRepository;
    private final FriendshipRepository friendshipRepository;
    private final FollowRepository followRepository;
    private final SocialGuard socialGuard;

    @Transactional(readOnly = true)
    public RelationshipResponse get(AuthUser viewer, Long targetId) {
        Long me = viewer.id();
        boolean self = me.equals(targetId);
        boolean admin = viewer.role() == AccountRole.ADMIN;
        Account target = accountRepository.findById(targetId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        boolean active = target.getStatus() == AccountStatus.ACTIVE;
        if (!self && !admin && (!active || socialGuard.hasBlocked(targetId, me))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }

        long friendCount = friendshipRepository.countFriends(targetId, FriendshipStatus.ACCEPTED);
        long followerCount = followRepository.countByIdFollowingId(targetId);
        long followingCount = followRepository.countByIdFollowerId(targetId);

        if (self) {
            return new RelationshipResponse(RelationshipStatus.SELF, false, false,
                    friendCount, followerCount, followingCount, 0);
        }
        if (socialGuard.hasBlocked(me, targetId)) {
            return new RelationshipResponse(RelationshipStatus.BLOCKED, false, false,
                    friendCount, followerCount, followingCount, 0);
        }
        if (!active || socialGuard.hasBlocked(targetId, me)) {
            return new RelationshipResponse(RelationshipStatus.NONE, false, false,
                    friendCount, followerCount, followingCount, 0);
        }
        long mutual = friendshipRepository.countMutualFriends(me, targetId);

        RelationshipStatus status = friendshipRepository.findBetween(me, targetId)
                .map(f -> f.getStatus() == FriendshipStatus.ACCEPTED ? RelationshipStatus.FRIENDS
                        : f.getSenderId().equals(me) ? RelationshipStatus.PENDING_SENT
                          : RelationshipStatus.PENDING_RECEIVED)
                .orElse(RelationshipStatus.NONE);

        return new RelationshipResponse(status,
                followRepository.existsById(new FollowId(me, targetId)),
                followRepository.existsById(new FollowId(targetId, me)),
                friendCount, followerCount, followingCount, mutual);
    }
}