package vn.neu.edu.social.interaction.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.interaction.entity.PostLike;
import vn.neu.edu.social.interaction.entity.PostLikeId;

import java.util.Collection;
import java.util.List;

public interface PostLikeRepository extends JpaRepository<PostLike, PostLikeId> {

    long countByIdPostId(Long postId);

    @Query("""
           select l.id.postId as id, count(l) as total
           from PostLike l
           where l.id.postId in :ids
           group by l.id.postId
           """)
    List<IdCount> countByPostIds(@Param("ids") Collection<Long> ids);

    @Query("select l.id.postId from PostLike l where l.id.accountId = :me and l.id.postId in :ids")
    List<Long> findLikedPostIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);

    Page<PostLike> findByIdPostIdOrderByCreatedAtDesc(Long postId, Pageable pageable);
}
