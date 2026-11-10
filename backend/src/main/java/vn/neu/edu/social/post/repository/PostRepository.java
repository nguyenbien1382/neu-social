package vn.neu.edu.social.post.repository;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.group.dto.GroupDocumentRow;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostVisibility;

import java.util.Collection;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * News feed: newest first, older than :before, at most :limit rows.
     * Native SQL because it checks friendships, follows, blocks and group_members in one statement.
     */
    @Query(value = """
            SELECT p.* FROM posts p
            JOIN accounts a ON a.id = p.author_id AND a.status = 'ACTIVE'
            WHERE p.status = 'VISIBLE'
              AND p.id < :before
              AND (p.is_anonymous OR NOT EXISTS (
                    SELECT 1 FROM blocks b
                    WHERE (b.blocker_id = :me AND b.blocked_id = p.author_id)
                       OR (b.blocker_id = p.author_id AND b.blocked_id = :me)))
              AND (
                    p.author_id = :me
                 OR (p.group_id IS NULL AND p.visibility IN ('PUBLIC', 'FRIENDS') AND EXISTS (
                        SELECT 1 FROM friendships f
                        WHERE f.status = 'ACCEPTED'
                          AND ((f.sender_id = :me AND f.receiver_id = p.author_id)
                            OR (f.sender_id = p.author_id AND f.receiver_id = :me))))
                 OR (p.group_id IS NULL AND p.visibility = 'PUBLIC' AND EXISTS (
                        SELECT 1 FROM follows fo
                        WHERE fo.follower_id = :me AND fo.following_id = p.author_id))
                 OR (p.group_id IS NOT NULL AND EXISTS (
                        SELECT 1 FROM group_members gm
                        JOIN study_groups g ON g.id = gm.group_id
                        WHERE gm.group_id = p.group_id AND gm.account_id = :me
                          AND gm.status = 'JOINED' AND g.status = 'ACTIVE'))
              )
            ORDER BY p.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findFeed(@Param("me") Long me, @Param("before") Long before, @Param("limit") int limit);

    /** Posts on a user's profile (not in groups), filtered by the visibilities the viewer may see. */
    @Query("""
           select p from Post p
           where p.authorId = :authorId and p.groupId is null
             and p.status = :status and p.visibility in :visibilities
             and p.id < :before
           order by p.id desc
           """)
    List<Post> findProfilePosts(@Param("authorId") Long authorId,
                                @Param("status") PostStatus status,
                                @Param("visibilities") Collection<PostVisibility> visibilities,
                                @Param("before") Long before,
                                Limit limit);

    @Query("select p from Post p join p.attachments f where f.id = :fileId")
    List<Post> findByAttachmentId(@Param("fileId") Long fileId);

    @Query("""
           select p.originalPostId as id, count(p) as total
           from Post p
           where p.originalPostId in :ids and p.status = :status
           group by p.originalPostId
           """)
    List<IdCount> countSharesByPostIds(@Param("ids") Collection<Long> ids, @Param("status") PostStatus status);

    /**
     * Posts inside one group, newest first, skipping authors in :excluded and non-ACTIVE accounts.
     * Anonymous posts are never skipped for blocks: otherwise a post vanishing after a block
     * would reveal who wrote it.
     */
    @Query("""
           select p from Post p
           where p.groupId = :groupId and p.status = :status and p.id < :before
             and (p.anonymous = true or p.authorId not in :excluded)
             and exists (select 1 from Account a where a.id = p.authorId and a.status = :accountStatus)
           order by p.id desc
           """)
    List<Post> findGroupPosts(@Param("groupId") Long groupId,
                              @Param("status") PostStatus status,
                              @Param("before") Long before,
                              @Param("excluded") Collection<Long> excluded,
                              @Param("accountStatus") AccountStatus accountStatus,
                              Limit limit);

    /** Files attached to visible posts of a group (the group's "documents" tab). */
    @Query(value = """
           select new vn.neu.edu.social.group.dto.GroupDocumentRow(
                  f.id, f.originalName, f.size, p.id, p.authorId, p.createdAt, p.anonymous)
           from Post p join p.attachments f
           where p.groupId = :groupId and p.status = :status and f.fileType = :fileType
           order by f.id desc
           """,
           countQuery = """
           select count(f) from Post p join p.attachments f
           where p.groupId = :groupId and p.status = :status and f.fileType = :fileType
           """)
    Page<GroupDocumentRow> findGroupDocuments(@Param("groupId") Long groupId,
                                              @Param("status") PostStatus status,
                                              @Param("fileType") FileType fileType,
                                              Pageable pageable);
}