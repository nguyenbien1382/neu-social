package vn.neu.edu.social.social.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.social.entity.BlockId;
import vn.neu.edu.social.social.entity.ChatBlock;

public interface ChatBlockRepository extends JpaRepository<ChatBlock, BlockId> {

    @Modifying
    @Query(value = "INSERT INTO chat_blocks (blocker_id, blocked_id) VALUES (:blockerId, :blockedId) ON CONFLICT (blocker_id, blocked_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("blockerId") Long blockerId, @Param("blockedId") Long blockedId);

    @Modifying
    @Query("delete from ChatBlock b where b.id = :id")
    int deleteIfExists(@Param("id") BlockId id);

    @Query("""
           select count(b) > 0 from ChatBlock b
           where (b.id.blockerId = :a and b.id.blockedId = :b)
              or (b.id.blockerId = :b and b.id.blockedId = :a)
           """)
    boolean existsEitherWay(@Param("a") Long a, @Param("b") Long b);

    Page<ChatBlock> findByIdBlockerIdOrderByCreatedAtDesc(Long blockerId, Pageable pageable);
}
