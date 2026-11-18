package vn.neu.edu.social.interaction.repository;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;

import java.util.Collection;
import java.util.List;

/**
 * "excluded" = IDs blocked with the viewer. Callers pass List.of(-1L) when there are none
 * (NOT IN () with an empty list behaves differently across Hibernate versions; no account has ID -1).
 * Anonymous comments are never excluded: hiding them after a block would reveal who wrote them.
 */
public interface CommentRepository extends JpaRepository<Comment, Long> {

    /** Level-1 comments, newest first, older than :before. */
    @Query("""
           select c from Comment c
           where c.postId = :postId and c.parentId is null and c.status = :status
             and c.id < :before and (c.anonymous = true or c.authorId not in :excluded)
           order by c.id desc
           """)
    List<Comment> findTopLevel(@Param("postId") Long postId, @Param("status") CommentStatus status,
                               @Param("before") Long before, @Param("excluded") Collection<Long> excluded,
                               Limit limit);

    /** Replies of one comment, oldest first, newer than :after. */
    @Query("""
           select c from Comment c
           where c.parentId = :parentId and c.status = :status
             and c.id > :after and (c.anonymous = true or c.authorId not in :excluded)
           order by c.id asc
           """)
    List<Comment> findReplies(@Param("parentId") Long parentId, @Param("status") CommentStatus status,
                              @Param("after") Long after, @Param("excluded") Collection<Long> excluded,
                              Limit limit);

    @Query("""
           select c.parentId as id, count(c) as total
           from Comment c
           where c.parentId in :ids and c.status = :status
             and (c.anonymous = true or c.authorId not in :excluded)
           group by c.parentId
           """)
    List<IdCount> countReplies(@Param("ids") Collection<Long> ids, @Param("status") CommentStatus status,
                               @Param("excluded") Collection<Long> excluded);

    @Query("""
           select c.postId as id, count(c) as total
           from Comment c
           where c.postId in :ids and c.status = :status
           group by c.postId
           """)
    List<IdCount> countByPostIds(@Param("ids") Collection<Long> ids, @Param("status") CommentStatus status);

    /** Posts holding a visible comment that uses this image (for the download permission check). */
    @Query("select c.postId from Comment c where c.imageFileId = :fileId and c.status = :status")
    List<Long> findPostIdsByImageFileId(@Param("fileId") Long fileId, @Param("status") CommentStatus status);

    long countByParentIdAndStatus(Long parentId, CommentStatus status);

    /**
     * Sets the status of everything below one comment: its direct replies and their replies
     * (depth is capped at 3, so two levels of descendants covers all of them).
     */
    @Modifying
    @Query("""
           update Comment c set c.status = :status
           where c.parentId = :id
              or c.parentId in (select d.id from Comment d where d.parentId = :id)
           """)
    int updateStatusOfDescendants(@Param("id") Long id, @Param("status") CommentStatus status);

    /**
     * Moves everything below one comment (replies and replies-of-replies, as in
     * {@link #updateStatusOfDescendants}) from one status to another; other statuses stay as they are.
     */
    @Modifying
    @Query("""
           update Comment c set c.status = :to
           where c.status = :from
             and (c.parentId = :id
                  or c.parentId in (select d.id from Comment d where d.parentId = :id))
           """)
    int moveDescendants(@Param("id") Long id,
                        @Param("from") CommentStatus from, @Param("to") CommentStatus to);
}
