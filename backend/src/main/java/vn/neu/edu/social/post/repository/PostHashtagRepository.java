package vn.neu.edu.social.post.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.post.entity.Post;

import java.time.LocalDateTime;
import java.util.List;

/** post_hashtags has no entity of its own: rows are rewritten from the post's text on every save. */
public interface PostHashtagRepository extends Repository<Post, Long> {

    @Modifying
    @Query(value = "DELETE FROM post_hashtags WHERE post_id = :postId", nativeQuery = true)
    int deleteByPostId(@Param("postId") Long postId);

    @Modifying
    @Query(value = "INSERT INTO post_hashtags (post_id, tag) VALUES (:postId, :tag) ON CONFLICT DO NOTHING",
           nativeQuery = true)
    int insert(@Param("postId") Long postId, @Param("tag") String tag);

    interface TrendingRow {
        String getTag();
        Long getTotal();
    }

    /**
     * Most used tags since :since, counting only posts anyone may see (public profile posts and posts in
     * public groups) by active accounts, so a trend never hints at private content.
     */
    @Query(value = """
           SELECT h.tag AS "tag", count(*) AS "total"
           FROM post_hashtags h
           JOIN posts p ON p.id = h.post_id
           JOIN accounts a ON a.id = p.author_id AND a.status = 'ACTIVE'
           LEFT JOIN study_groups g ON g.id = p.group_id
           WHERE p.status = 'VISIBLE' AND p.created_at >= :since
             AND ((p.group_id IS NULL AND p.visibility = 'PUBLIC')
               OR (g.status = 'ACTIVE' AND g.privacy = 'PUBLIC'))
           GROUP BY h.tag
           ORDER BY count(*) DESC, h.tag
           LIMIT :limit
           """, nativeQuery = true)
    List<TrendingRow> trending(@Param("since") LocalDateTime since, @Param("limit") int limit);
}
