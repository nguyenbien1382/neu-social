package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.repository.GroupInviteRepository;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.entity.Block;
import vn.neu.edu.social.social.entity.BlockId;
import vn.neu.edu.social.social.entity.ChatBlock;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.repository.ChatBlockRepository;
import vn.neu.edu.social.social.repository.FollowRepository;
import vn.neu.edu.social.social.repository.FriendshipRepository;

@Service
@RequiredArgsConstructor
public class BlockService {

    private final BlockRepository blockRepository;
    private final ChatBlockRepository chatBlockRepository;
    private final FollowRepository followRepository;
    private final FriendshipRepository friendshipRepository;
    private final GroupInviteRepository groupInviteRepository;
    private final NotificationService notificationService;
    private final AccountRepository accountRepository;
    private final UserCardMapper userCards;

    @Transactional
    public void block(Long me, Long targetId) {
        if (me.equals(targetId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể chặn chính mình");
        }
        friendshipRepository.lockPair(Math.min(me, targetId), Math.max(me, targetId));
        boolean blockable = accountRepository.findById(targetId)
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE && a.getRole() == AccountRole.USER)
                .isPresent();
        if (!blockable || blockRepository.existsById(new BlockId(targetId, me))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        if (blockRepository.insertIgnore(me, targetId) == 0) {
            return;
        }

        // Full profile block supersedes any message-only block I previously set for this user
        chatBlockRepository.deleteIfExists(new BlockId(me, targetId));

        // Blocking drops follows and group invites, while keeping ACCEPTED friendships hidden
        followRepository.deleteBetween(me, targetId);
        groupInviteRepository.deleteBetween(me, targetId);
        notificationService.removeFollow(me, targetId);
        notificationService.removeFollow(targetId, me);
        // A pending request in either direction is dropped (with its notification): otherwise it would
        // stay in the incoming list and could still be accepted. Unblocking does not bring it back.
        friendshipRepository.findBetween(me, targetId)
                .filter(f -> f.getStatus() == FriendshipStatus.PENDING)
                .ifPresent(f -> {
                    friendshipRepository.delete(f);
                    notificationService.removeFriendRequest(f.getReceiverId(), f.getSenderId());
                });
        notificationService.refresh(me);
    }

    @Transactional
    public void unblock(Long me, Long targetId) {
        if (blockRepository.deleteIfExists(new BlockId(me, targetId)) > 0) {
            notificationService.refresh(me);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> blockedUsers(Long me, int page, int size) {
        Page<Block> p = blockRepository.findByIdBlockerIdOrderByCreatedAtDesc(me, PageRequest.of(page, size));
        return userCards.toPageIncludingLocked(p, b -> b.getId().getBlockedId(), Block::getCreatedAt);
    }

    @Transactional
    public void blockMessages(Long me, Long targetId) {
        if (me.equals(targetId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể chặn chính mình");
        }
        friendshipRepository.lockPair(Math.min(me, targetId), Math.max(me, targetId));
        boolean blockable = accountRepository.findById(targetId)
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE && a.getRole() == AccountRole.USER)
                .isPresent();
        if (!blockable || blockRepository.existsById(new BlockId(targetId, me))) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        if (blockRepository.existsById(new BlockId(me, targetId))) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn đã chặn trang cá nhân của người dùng này");
        }
        chatBlockRepository.insertIgnore(me, targetId);
    }

    @Transactional
    public void unblockMessages(Long me, Long targetId) {
        chatBlockRepository.deleteIfExists(new BlockId(me, targetId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> chatBlockedUsers(Long me, int page, int size) {
        Page<ChatBlock> p = chatBlockRepository.findByIdBlockerIdOrderByCreatedAtDesc(me, PageRequest.of(page, size));
        return userCards.toPageIncludingLocked(p, b -> b.getId().getBlockedId(), ChatBlock::getCreatedAt);
    }
}