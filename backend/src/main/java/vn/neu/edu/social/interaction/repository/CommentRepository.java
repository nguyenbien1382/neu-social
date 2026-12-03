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

    /** Level-1 comments, newest first, older than :before (ACTIVE authors only). */
    @Query("""
           select c from Comment c
           where c.postId = :postId and c.parentId is null and c.status = :status
             and c.id < :before and (c.anonymous = true or c.authorId not in :excluded)
             and exists (select 1 from Account a where a.id = c.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           order by c.id desc
           """)
    List<Comment> findTopLevel(@Param("postId") Long postId, @Param("status") CommentStatus status,
                               @Param("before") Long before, @Param("excluded") Collection<Long> excluded,
                               Limit limit);

    /** Replies of one comment, oldest first, newer than :after (ACTIVE authors only). */
    @Query("""
           select c from Comment c
           where c.parentId = :parentId and c.status = :status
             and c.id > :after and (c.anonymous = true or c.authorId not in :excluded)
             and exists (select 1 from Account a where a.id = c.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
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
             and exists (select 1 from Account a where a.id = c.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           group by c.parentId
           """)
    List<IdCount> countReplies(@Param("ids") Collection<Long> ids, @Param("status") CommentStatus status,
                               @Param("excluded") Collection<Long> excluded);

    @Query("""
           select c.postId as id, count(c) as total
           from Comment c
           where c.postId in :ids and c.status = :status
             and exists (select 1 from Account a where a.id = c.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           group by c.postId
           """)
    List<IdCount> countByPostIds(@Param("ids") Collection<Long> ids, @Param("status") CommentStatus status);

    /** Visible comments holding this image (for the download permission check). */
    List<Comment> findByImageFileIdAndStatus(Long imageFileId, CommentStatus status);

    @Query("select c.id from Comment c where c.postId = :postId")
    List<Long> findIdsByPostId(@Param("postId") Long postId);

    @Query("select c.id from Comment c where c.postId in :postIds")
    List<Long> findIdsByPostIdIn(@Param("postIds") Collection<Long> postIds);

    @Query("""
           select c.id from Comment c
           where c.id in :ids and c.status = :status
             and exists (select 1 from Account a where a.id = c.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    List<Long> findActiveVisibleIds(@Param("ids") Collection<Long> ids, @Param("status") CommentStatus status);

    @Query("""
           select c.id from Comment c
           where c.parentId = :id
              or c.parentId in (select d.id from Comment d where d.parentId = :id)
           """)
    List<Long> findDescendantIds(@Param("id") Long id);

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

    /** Marks VISIBLE descendants as cascade-hidden when an admin hides their ancestor. */
    @Modifying
    @Query("""
           update Comment c set c.status = vn.neu.edu.social.interaction.entity.CommentStatus.HIDDEN,
                                c.cascadeHidden = true
           where c.status = vn.neu.edu.social.interaction.entity.CommentStatus.VISIBLE
             and (c.parentId = :id
                  or c.parentId in (select d.id from Comment d where d.parentId = :id))
           """)
    int cascadeHideDescendants(@Param("id") Long id);

    /** Restores only descendants that were cascade-hidden (never resurrects independently moderated replies). */
    @Modifying
    @Query("""
           update Comment c set c.status = vn.neu.edu.social.interaction.entity.CommentStatus.VISIBLE,
                                c.cascadeHidden = false
           where c.status = vn.neu.edu.social.interaction.entity.CommentStatus.HIDDEN
             and c.cascadeHidden = true
             and (c.parentId = :id
                  or c.parentId in (select d.id from Comment d where d.parentId = :id))
           """)
    int restoreCascadeHiddenDescendants(@Param("id") Long id);
}
