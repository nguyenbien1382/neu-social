package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.social.entity.BlockId;
import vn.neu.edu.social.social.entity.FriendshipStatus;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.repository.ChatBlockRepository;
import vn.neu.edu.social.social.repository.FriendshipRepository;

@Component
@RequiredArgsConstructor
public class SocialGuard {

    private final AccountRepository accountRepository;
    private final FriendshipRepository friendshipRepository;
    private final BlockRepository blockRepository;
    private final ChatBlockRepository chatBlockRepository;

    public boolean areFriends(Long a, Long b) {
        // A friendship is kept while one side blocks the other, but it does not count until unblocked
        return !a.equals(b)
                && friendshipRepository.existsBetweenWithStatus(a, b, FriendshipStatus.ACCEPTED)
                && !isBlocked(a, b);
    }

    /** Did blocker block blocked? (one direction) */
    public boolean hasBlocked(Long blocker, Long blocked) {
        return blockRepository.existsById(new BlockId(blocker, blocked));
    }

    /** Is there a block between a and b, in either direction? */
    public boolean isBlocked(Long a, Long b) {
        return blockRepository.existsEitherWay(a, b);
    }

    /** Did blocker block direct messages from blocked? (one direction) */
    public boolean hasBlockedMessages(Long blocker, Long blocked) {
        return chatBlockRepository.existsById(new BlockId(blocker, blocked));
    }

    /** Is there a message-only block between a and b, in either direction? */
    public boolean isMessageBlocked(Long a, Long b) {
        return chatBlockRepository.existsEitherWay(a, b);
    }

    /** Is direct messaging blocked between a and b (either full profile block or message-only block)? */
    public boolean isChatBlocked(Long a, Long b) {
        return isBlocked(a, b) || isMessageBlocked(a, b);
    }

    public boolean isActive(Long accountId) {
        return accountRepository.findById(accountId)
                .map(a -> a.getStatus() == AccountStatus.ACTIVE)
                .orElse(false);
    }

    public void requireActive(Long accountId) {
        if (!isActive(accountId)) {
            throw new AppException(HttpStatus.FORBIDDEN, "Tài khoản của bạn hiện không thể thực hiện thao tác này");
        }
    }

    /**
     * Checks that "me" may interact with target: not myself, target exists, is an ACTIVE USER
     * (never an ADMIN), and no block in either direction.
     */
    public void requireReachable(Long me, Long targetId) {
        if (me.equals(targetId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể thực hiện thao tác này với chính mình");
        }
        boolean reachableUser = accountRepository.findById(targetId)
                .map(a -> a.getStatus() == AccountStatus.ACTIVE && a.getRole() == AccountRole.USER)
                .orElse(false);
        if (!reachableUser || hasBlocked(targetId, me)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        if (hasBlocked(me, targetId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Bạn đã chặn người dùng này");
        }
    }
}