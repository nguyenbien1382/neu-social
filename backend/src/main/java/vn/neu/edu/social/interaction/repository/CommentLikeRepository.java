package vn.neu.edu.social.interaction.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.interaction.entity.CommentLike;

import java.util.Collection;
import java.util.List;

public interface CommentLikeRepository extends JpaRepository<CommentLike, CommentLike.Id> {

    @Modifying
    @Query(value = "INSERT INTO comment_likes (comment_id, account_id) VALUES (:commentId, :accountId) ON CONFLICT (comment_id, account_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("commentId") Long commentId, @Param("accountId") Long accountId);

    @Modifying
    @Query("delete from CommentLike l where l.id = :id")
    int deleteIfExists(@Param("id") CommentLike.Id id);

    @Query("""
           select count(l) from CommentLike l
           where l.id.commentId = :commentId
             and exists (select 1 from Account a where a.id = l.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    long countByIdCommentId(@Param("commentId") Long commentId);

    @Query("""
           select l.id.commentId as id, count(l) as total from CommentLike l
           where l.id.commentId in :ids
             and exists (select 1 from Account a where a.id = l.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           group by l.id.commentId
           """)
    List<IdCount> countByCommentIds(@Param("ids") Collection<Long> ids);

    @Query("select l.id.commentId from CommentLike l where l.id.accountId = :me and l.id.commentId in :ids")
    List<Long> findLikedCommentIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);
}
