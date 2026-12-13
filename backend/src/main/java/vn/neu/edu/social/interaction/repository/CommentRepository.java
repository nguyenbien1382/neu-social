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
import java.util.Optional;

/**
 * "excluded" = IDs blocked with the viewer. Callers pass List.of(-1L) when there are none
 * (NOT IN () with an empty list behaves differently across Hibernate versions; no account has ID -1).
 * Anonymous comments are never excluded: hiding them after a block would reveal who wrote them.
 */
public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('comment_post:' || CAST(:postId AS TEXT)))",
           nativeQuery = true)
    void lockPostComments(@Param("postId") long postId);

    /** Lightweight scalar lookup so Comment is not cached in L1 before acquiring lockPostComments. */
    @Query("select c.postId from Comment c where c.id = :id")
    Optional<Long> findPostIdById(@Param("id") Long id);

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

    /** Level-1 comments for ADMIN viewers (includes locked authors, ignores blocks). */
    @Query("""
           select c from Comment c
           where c.postId = :postId and c.parentId is null and c.status = :status
             and c.id < :before
           order by c.id desc
           """)
    List<Comment> findTopLevelForAdmin(@Param("postId") Long postId, @Param("status") CommentStatus status,
                                       @Param("before") Long before, Limit limit);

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

    /** Replies of one comment for ADMIN viewers (includes locked authors, ignores blocks). */
    @Query("""
           select c from Comment c
           where c.parentId = :parentId and c.status = :status
             and c.id > :after
           order by c.id asc
           """)
    List<Comment> findRepliesForAdmin(@Param("parentId") Long parentId, @Param("status") CommentStatus status,
                                      @Param("after") Long after, Limit limit);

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
           select c.parentId as id, count(c) as total
           from Comment c
           where c.parentId in :ids and c.status = :status
           group by c.parentId
           """)
    List<IdCount> countRepliesForAdmin(@Param("ids") Collection<Long> ids, @Param("status") CommentStatus status);

    @Query("""
           select c.postId as id, count(c) as total
           from Comment c
           where c.postId in :ids and c.status = :status
             and exists (select 1 from Account a where a.id = c.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
             and (c.parentId is null or exists (
                   select 1 from Comment p1
                   where p1.id = c.parentId and p1.status = :status
                     and exists (select 1 from Account a1 where a1.id = p1.authorId
                                 and a1.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
                     and (p1.parentId is null or exists (
                           select 1 from Comment p2
                           where p2.id = p1.parentId and p2.status = :status
                             and exists (select 1 from Account a2 where a2.id = p2.authorId
                                         and a2.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)))))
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

    @Modifying
    @Query("""
           update Comment c set c.status = vn.neu.edu.social.interaction.entity.CommentStatus.DELETED
           where c.postId = :postId and c.status <> vn.neu.edu.social.interaction.entity.CommentStatus.DELETED
           """)
    int softDeleteByPostId(@Param("postId") Long postId);

    @Modifying
    @Query("""
           update Comment c set c.status = vn.neu.edu.social.interaction.entity.CommentStatus.DELETED
           where c.postId in :postIds and c.status <> vn.neu.edu.social.interaction.entity.CommentStatus.DELETED
           """)
    int softDeleteByPostIdIn(@Param("postIds") Collection<Long> postIds);

    /** Restores only descendants that were cascade-hidden (never resurrects replies under independently hidden parents). */
    @Modifying
    @Query("""
           update Comment c set c.status = vn.neu.edu.social.interaction.entity.CommentStatus.VISIBLE,
                                c.cascadeHidden = false
           where c.status = vn.neu.edu.social.interaction.entity.CommentStatus.HIDDEN
             and c.cascadeHidden = true
             and (c.parentId = :id
                  or c.parentId in (select d.id from Comment d
                                    where d.parentId = :id
                                      and d.status = vn.neu.edu.social.interaction.entity.CommentStatus.HIDDEN
                                      and d.cascadeHidden = true))
           """)
    int restoreCascadeHiddenDescendants(@Param("id") Long id);
}
