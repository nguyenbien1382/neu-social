package vn.neu.edu.social.post.repository;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.file.entity.FileType;
import vn.neu.edu.social.group.dto.GroupDocumentRow;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostVisibility;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * SQL version of PostAccessPolicy.canView for a non-admin viewer :me (post alias "p").
     * Keep the two in sync. Splice it in as {@code AND (""" + VIEWABLE_BY_ME + """\n)}: text blocks
     * strip trailing spaces, so a bare {@code AND """ + ...} would glue "AND" onto the fragment.
     */
    String VIEWABLE_BY_ME = """
            p.status <> 'DELETED'
            AND (p.group_id IS NULL OR EXISTS (
                  SELECT 1 FROM study_groups g
                  WHERE g.id = p.group_id AND g.status = 'ACTIVE'
                    AND (g.privacy = 'PUBLIC' OR EXISTS (
                          SELECT 1 FROM group_members gm
                          WHERE gm.group_id = g.id AND gm.account_id = :me
                            AND gm.status = 'JOINED'))))
            AND (p.author_id = :me OR (
                  p.status = 'VISIBLE'
              AND EXISTS (SELECT 1 FROM accounts a WHERE a.id = p.author_id AND a.status = 'ACTIVE')
              AND (p.is_anonymous OR NOT EXISTS (
                    SELECT 1 FROM blocks b
                    WHERE (b.blocker_id = :me AND b.blocked_id = p.author_id)
                       OR (b.blocker_id = p.author_id AND b.blocked_id = :me)))
              AND (
                    p.group_id IS NOT NULL
                 OR p.visibility = 'PUBLIC'
                 OR (p.visibility = 'FRIENDS' AND EXISTS (
                        SELECT 1 FROM friendships f
                        WHERE f.status = 'ACCEPTED'
                          AND ((f.sender_id = :me AND f.receiver_id = p.author_id)
                            OR (f.sender_id = p.author_id AND f.receiver_id = :me))))
              )))
            """;

    /**
     * News feed: newest first, older than :before, at most :limit rows.
     * Native SQL because it checks friendships, follows, blocks and group_members in one statement.
     * With includeMine = false it is the "Following" feed: only other people's posts.
     */
    @Query(value = """
            SELECT p.* FROM posts p
            JOIN accounts a ON a.id = p.author_id AND a.status = 'ACTIVE'
            WHERE p.status = 'VISIBLE'
              AND p.id < :before
              AND (:includeMine OR p.author_id <> :me)
              AND (p.is_anonymous OR NOT EXISTS (
                    SELECT 1 FROM blocks b
                    WHERE (b.blocker_id = :me AND b.blocked_id = p.author_id)
                       OR (b.blocker_id = p.author_id AND b.blocked_id = :me)))
              AND (
                    (p.author_id = :me AND (p.group_id IS NULL OR EXISTS (
                        SELECT 1 FROM study_groups mg
                        WHERE mg.id = p.group_id AND mg.status = 'ACTIVE'
                          AND (mg.privacy = 'PUBLIC' OR EXISTS (
                                SELECT 1 FROM group_members mgm
                                WHERE mgm.group_id = mg.id AND mgm.account_id = :me
                                  AND mgm.status = 'JOINED')))))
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
                 -- posts about a course I follow, if anyone may see them (public post, or in a public group)
                 OR (p.course_id IS NOT NULL
                     AND EXISTS (SELECT 1 FROM course_follows cf
                                 WHERE cf.account_id = :me AND cf.course_id = p.course_id)
                     AND ((p.group_id IS NULL AND p.visibility = 'PUBLIC')
                       OR (p.group_id IS NOT NULL AND EXISTS (
                              SELECT 1 FROM study_groups pg
                              WHERE pg.id = p.group_id AND pg.status = 'ACTIVE' AND pg.privacy = 'PUBLIC'))))
              )
            ORDER BY p.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findFeed(@Param("me") Long me, @Param("includeMine") boolean includeMine,
                        @Param("before") Long before, @Param("limit") int limit);

    /** Visible posts about one course that :me may see, newest first. */
    @Query(value = """
            SELECT p.* FROM posts p
            WHERE p.course_id = :courseId AND p.status = 'VISIBLE' AND p.id < :before
              AND (""" + VIEWABLE_BY_ME + """
            )
            ORDER BY p.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findCoursePosts(@Param("me") Long me, @Param("courseId") Long courseId,
                               @Param("before") Long before, @Param("limit") int limit);

    /**
     * Questions :me may see, newest first. :state 0 = all, 1 = unanswered (no visible comment),
     * 2 = unsolved (no visible accepted answer), 3 = solved. :courseId -1 = any course.
     */
    @Query(value = """
            SELECT p.* FROM posts p
            WHERE p.post_type = 'QUESTION' AND p.status = 'VISIBLE' AND p.id < :before
              AND (:courseId = -1 OR p.course_id = :courseId)
              AND (:state = 0
                OR (:state = 1 AND NOT EXISTS (SELECT 1 FROM comments c
                                               JOIN accounts ca ON ca.id = c.author_id AND ca.status = 'ACTIVE'
                                               WHERE c.post_id = p.id AND c.status = 'VISIBLE'
                                                 AND (c.parent_id IS NULL OR EXISTS (
                                                       SELECT 1 FROM comments p1
                                                       JOIN accounts a1 ON a1.id = p1.author_id AND a1.status = 'ACTIVE'
                                                       WHERE p1.id = c.parent_id AND p1.status = 'VISIBLE'
                                                         AND (p1.parent_id IS NULL OR EXISTS (
                                                               SELECT 1 FROM comments p2
                                                               JOIN accounts a2 ON a2.id = p2.author_id AND a2.status = 'ACTIVE'
                                                               WHERE p2.id = p1.parent_id AND p2.status = 'VISIBLE'))))))
                OR (:state = 2 AND NOT EXISTS (SELECT 1 FROM comments c
                                               JOIN accounts ca ON ca.id = c.author_id AND ca.status = 'ACTIVE'
                                               WHERE c.id = p.accepted_comment_id AND c.status = 'VISIBLE'))
                OR (:state = 3 AND EXISTS (SELECT 1 FROM comments c
                                           JOIN accounts ca ON ca.id = c.author_id AND ca.status = 'ACTIVE'
                                           WHERE c.id = p.accepted_comment_id AND c.status = 'VISIBLE')))
              AND (""" + VIEWABLE_BY_ME + """
            )
            ORDER BY p.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findQuestions(@Param("me") Long me, @Param("state") int state, @Param("courseId") long courseId,
                             @Param("before") Long before, @Param("limit") int limit);

    /** Batch-filters a set of post IDs to only those viewable by non-admin :me. */
    @Query(value = """
            SELECT p.* FROM posts p
            WHERE p.id IN (:ids)
              AND (""" + VIEWABLE_BY_ME + """
            )
            """, nativeQuery = true)
    List<Post> findViewableByIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);

    /** Visible posts with this #hashtag that :me may see, newest first. */
    @Query(value = """
            SELECT p.* FROM posts p
            WHERE p.status = 'VISIBLE' AND p.id < :before
              AND EXISTS (SELECT 1 FROM post_hashtags h WHERE h.post_id = p.id AND h.tag = :tag)
              AND (""" + VIEWABLE_BY_ME + """
            )
            ORDER BY p.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findByHashtag(@Param("me") Long me, @Param("tag") String tag,
                             @Param("before") Long before, @Param("limit") int limit);

    /** A group's pinned announcements, most recently pinned first. */
    @Query("""
           select p from Post p
           where p.groupId = :groupId and p.status = :status and p.pinnedAt is not null
           order by p.pinnedAt desc
           """)
    List<Post> findPinned(@Param("groupId") Long groupId, @Param("status") PostStatus status);

    @Query("""
           select count(p) from Post p
           where p.groupId = :groupId and p.status = :status and p.pinnedAt is not null
             and exists (select 1 from Account a where a.id = p.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    long countPinned(@Param("groupId") Long groupId, @Param("status") PostStatus status);

    @Modifying
    @Query("""
           update Post p
           set p.status = vn.neu.edu.social.post.entity.PostStatus.DELETED,
               p.pinnedAt = null
           where p.groupId = :groupId
             and p.status <> vn.neu.edu.social.post.entity.PostStatus.DELETED
           """)
    int softDeleteByGroupId(@Param("groupId") Long groupId);

    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('group_pin:' || CAST(:groupId AS TEXT)))", nativeQuery = true)
    void lockGroupForPin(@Param("groupId") long groupId);

    /** Publicly viewable posts per course by ACTIVE authors (never leaks private/ONLY_ME/deleted-group counts). */
    @Query(value = """
           SELECT p.course_id AS id, COUNT(*) AS total
           FROM posts p
           JOIN accounts a ON a.id = p.author_id AND a.status = 'ACTIVE'
           LEFT JOIN study_groups g ON g.id = p.group_id
           WHERE p.course_id IN (:ids)
             AND p.status = 'VISIBLE'
             AND ((p.group_id IS NULL AND p.visibility = 'PUBLIC')
               OR (p.group_id IS NOT NULL AND g.status = 'ACTIVE' AND g.privacy = 'PUBLIC'))
           GROUP BY p.course_id
           """, nativeQuery = true)
    List<IdCount> countPublicByCourseIds(@Param("ids") Collection<Long> ids);

    /** Posts :me saved before cursor :before (saved_posts.id), most recently saved first, that :me may still see. */
    @Query(value = """
            SELECT p.* FROM saved_posts s
            JOIN posts p ON p.id = s.post_id
            WHERE s.account_id = :me
              AND s.id < :before
              AND (""" + VIEWABLE_BY_ME + """
            )
            ORDER BY s.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findSaved(@Param("me") Long me, @Param("before") Long before, @Param("limit") int limit);

    /** Posts :me liked before cursor :before (post_likes.id), most recently liked first, that :me may still see. */
    @Query(value = """
            SELECT p.* FROM post_likes l
            JOIN posts p ON p.id = l.post_id
            WHERE l.account_id = :me
              AND l.id < :before
              AND (""" + VIEWABLE_BY_ME + """
            )
            ORDER BY l.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Post> findLiked(@Param("me") Long me, @Param("before") Long before, @Param("limit") int limit);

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

    /**
     * Images attached to a user's profile posts (same filter as {@link #findProfilePosts}), newest
     * post first. Anonymous posts are skipped so a photo never reveals who wrote them.
     */
    @Query(value = """
           select new vn.neu.edu.social.post.dto.ProfilePhotoRow(f, p.id, p.createdAt)
           from Post p join p.attachments f
           where p.authorId = :authorId and p.groupId is null and p.anonymous = false
             and p.status = :status and p.visibility in :visibilities and f.fileType = :fileType
           order by p.createdAt desc, p.id desc, f.id asc
           """,
           countQuery = """
           select count(f) from Post p join p.attachments f
           where p.authorId = :authorId and p.groupId is null and p.anonymous = false
             and p.status = :status and p.visibility in :visibilities and f.fileType = :fileType
           """)
    Page<vn.neu.edu.social.post.dto.ProfilePhotoRow> findProfilePhotos(
            @Param("authorId") Long authorId,
            @Param("status") PostStatus status,
            @Param("visibilities") Collection<PostVisibility> visibilities,
            @Param("fileType") FileType fileType,
            Pageable pageable);

    @Query("select p.id from Post p where p.groupId = :groupId")
    List<Long> findIdsByGroupId(@Param("groupId") Long groupId);

    @Query("select p from Post p join p.attachments f where f.id = :fileId")
    List<Post> findByAttachmentId(@Param("fileId") Long fileId);

    @Query("""
           select p.originalPostId as id, count(p) as total
           from Post p
           where p.originalPostId in :ids and p.status = :status
             and exists (select 1 from Account a where a.id = p.authorId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
             and (p.groupId is null or exists (select 1 from StudyGroup g where g.id = p.groupId
                         and g.status = vn.neu.edu.social.group.entity.GroupStatus.ACTIVE))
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

    /** Group posts for an ADMIN viewer (includes locked authors and ignores personal blocks). */
    @Query("""
           select p from Post p
           where p.groupId = :groupId and p.status = :status and p.id < :before
           order by p.id desc
           """)
    List<Post> findGroupPostsForAdmin(@Param("groupId") Long groupId,
                                      @Param("status") PostStatus status,
                                      @Param("before") Long before,
                                      Limit limit);

    /**
     * Files attached to visible posts of a group (the group's "documents" tab). Same author rules as
     * {@link #findGroupPosts}: no authors in :excluded (blocked with the viewer; never for anonymous
     * posts) and only ACTIVE accounts. Filtering here, not afterwards, keeps every page full.
     */
    @Query(value = """
           select new vn.neu.edu.social.group.dto.GroupDocumentRow(
                  f.id, f.originalName, f.size, p.id, p.authorId, p.createdAt, p.anonymous)
           from Post p join p.attachments f
           where p.groupId = :groupId and p.status = :status and f.fileType = :fileType
             and (p.anonymous = true or p.authorId not in :excluded)
             and exists (select 1 from Account a where a.id = p.authorId and a.status = :accountStatus)
           order by f.id desc, p.id desc
           """,
           countQuery = """
           select count(f) from Post p join p.attachments f
           where p.groupId = :groupId and p.status = :status and f.fileType = :fileType
             and (p.anonymous = true or p.authorId not in :excluded)
             and exists (select 1 from Account a where a.id = p.authorId and a.status = :accountStatus)
           """)
    Page<GroupDocumentRow> findGroupDocuments(@Param("groupId") Long groupId,
                                              @Param("status") PostStatus status,
                                              @Param("fileType") FileType fileType,
                                              @Param("excluded") Collection<Long> excluded,
                                              @Param("accountStatus") AccountStatus accountStatus,
                                              Pageable pageable);

    /**
     * Admin post table, newest first. :pattern matches the content, :author the author's name, email
     * or student code (both "%%" for no filter). :reported is 0 = any, 1 = has pending reports,
     * 2 = has none. Posts inside DELETED groups are excluded.
     */
    @Query("""
           select p from Post p
           where p.status in :statuses
             and (p.groupId is null or exists (select 1 from StudyGroup g
                  where g.id = p.groupId and g.status <> vn.neu.edu.social.group.entity.GroupStatus.DELETED))
             and lower(coalesce(p.content, '')) like :pattern escape '\\'
             and exists (select 1 from Profile pr join pr.account a
                         where pr.accountId = p.authorId
                           and (lower(pr.fullName) like :author escape '\\' or lower(a.email) like :author escape '\\'
                                or lower(coalesce(pr.studentCode, '')) like :author escape '\\'))
             and (:reported = 0
                  or (:reported = 1 and exists (select 1 from Report r
                        where r.targetType = :reportType and r.targetId = p.id and r.status = :reportStatus))
                  or (:reported = 2 and not exists (select 1 from Report r
                        where r.targetType = :reportType and r.targetId = p.id and r.status = :reportStatus)))
           order by p.id desc
           """)
    Page<Post> searchForAdmin(@Param("statuses") Collection<PostStatus> statuses,
                              @Param("pattern") String pattern,
                              @Param("author") String author,
                              @Param("reported") int reported,
                              @Param("reportType") ReportTargetType reportType,
                              @Param("reportStatus") ReportStatus reportStatus,
                              Pageable pageable);
}