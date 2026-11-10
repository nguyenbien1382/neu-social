package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.social.dto.UserListItem;
import vn.neu.edu.social.social.entity.Block;
import vn.neu.edu.social.social.entity.BlockId;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.repository.FollowRepository;

@Service
@RequiredArgsConstructor
public class BlockService {

    private final BlockRepository blockRepository;
    private final FollowRepository followRepository;
    private final AccountRepository accountRepository;
    private final UserCardMapper userCards;

    @Transactional
    public void block(Long me, Long targetId) {
        if (me.equals(targetId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Không thể chặn chính mình");
        }
        if (!accountRepository.existsById(targetId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
        }
        BlockId id = new BlockId(me, targetId);
        if (blockRepository.existsById(id)) {
            return;
        }
        blockRepository.save(new Block(id));

        // Blocking drops follows but keeps the friendship row: while the block exists SocialGuard and the
        // friend queries treat the pair as non-friends, and unblocking restores the friendship.
        followRepository.deleteBetween(me, targetId);
    }

    @Transactional
    public void unblock(Long me, Long targetId) {
        blockRepository.deleteById(new BlockId(me, targetId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserListItem> blockedUsers(Long me, int page, int size) {
        Page<Block> p = blockRepository.findByIdBlockerIdOrderByCreatedAtDesc(me, PageRequest.of(page, size));
        return userCards.toPage(p, b -> b.getId().getBlockedId(), Block::getCreatedAt);
    }
}