package vn.neu.edu.social.interaction.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.interaction.entity.PostLike;
import vn.neu.edu.social.interaction.entity.PostLikeId;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, PostLikeId> {

    @Modifying
    @Query(value = "INSERT INTO post_likes (post_id, account_id) VALUES (:postId, :accountId) ON CONFLICT (post_id, account_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("postId") Long postId, @Param("accountId") Long accountId);

    @Modifying
    @Query("delete from PostLike l where l.id = :id")
    int deleteIfExists(@Param("id") PostLikeId id);

    @Query(value = "SELECT id FROM post_likes WHERE post_id = :postId AND account_id = :accountId", nativeQuery = true)
    Optional<Long> findCursorId(@Param("postId") Long postId, @Param("accountId") Long accountId);

    @Query("""
           select count(l) from PostLike l
           where l.id.postId = :postId
             and exists (select 1 from Account a where a.id = l.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    long countByIdPostId(@Param("postId") Long postId);

    @Query("""
           select l.id.postId as id, count(l) as total
           from PostLike l
           where l.id.postId in :ids
             and exists (select 1 from Account a where a.id = l.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           group by l.id.postId
           """)
    List<IdCount> countByPostIds(@Param("ids") Collection<Long> ids);

    @Query("select l.id.postId from PostLike l where l.id.accountId = :me and l.id.postId in :ids")
    List<Long> findLikedPostIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);

    @Query(value = """
           select l from PostLike l
           where l.id.postId = :postId
             and l.id.accountId not in :excluded
             and exists (select 1 from Account a where a.id = l.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           order by l.createdAt desc, l.id.accountId desc
           """,
           countQuery = """
           select count(l) from PostLike l
           where l.id.postId = :postId
             and l.id.accountId not in :excluded
             and exists (select 1 from Account a where a.id = l.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    Page<PostLike> findActiveLikers(@Param("postId") Long postId,
                                    @Param("excluded") Collection<Long> excluded,
                                    Pageable pageable);

    Page<PostLike> findByIdPostIdOrderByCreatedAtDesc(Long postId, Pageable pageable);
}
