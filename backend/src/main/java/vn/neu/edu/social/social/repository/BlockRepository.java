package vn.neu.edu.social.social.repository;

import vn.neu.edu.social.social.entity.Block;
import vn.neu.edu.social.social.entity.BlockId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BlockRepository extends JpaRepository<Block, BlockId> {

    @Modifying
    @Query(value = "INSERT INTO blocks (blocker_id, blocked_id) VALUES (:blockerId, :blockedId) ON CONFLICT (blocker_id, blocked_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("blockerId") Long blockerId, @Param("blockedId") Long blockedId);

    @Modifying
    @Query("delete from Block b where b.id = :id")
    int deleteIfExists(@Param("id") BlockId id);

    @Query("""
           select count(b) > 0 from Block b
           where (b.id.blockerId = :a and b.id.blockedId = :b)
              or (b.id.blockerId = :b and b.id.blockedId = :a)
           """)
    boolean existsEitherWay(@Param("a") Long a, @Param("b") Long b);

    Page<Block> findByIdBlockerIdOrderByCreatedAtDesc(Long blockerId, Pageable pageable);

    // For filtering feeds and search in Phases 4 and 8: everyone blocked with me, in either direction
    @Query("""
           select case when b.id.blockerId = :id then b.id.blockedId else b.id.blockerId end
           from Block b
           where b.id.blockerId = :id or b.id.blockedId = :id
           """)
    List<Long> findIdsBlockedWith(@Param("id") Long id);
}