package vn.neu.edu.social.search.repository;

/**
 * Every search query as a constant, so the visibility rule is written once and reused.
 * The LIKE escape character is "!", not a backslash, to avoid quoting trouble in native queries.
 * Never use "::" casts here: Hibernate reads ":" as the start of a parameter.
 */
final class SearchSql {

    private SearchSql() {}

    // ---------- shared pieces (post alias p, author account a, group g) ----------

    static final String FRIEND_OF_AUTHOR = """
            EXISTS (SELECT 1 FROM friendships f
                    WHERE f.status = 'ACCEPTED'
                      AND ((f.sender_id = :me AND f.receiver_id = p.author_id)
                        OR (f.sender_id = p.author_id AND f.receiver_id = :me)))
            """;

    /** Ranking only: an anonymous post must not rise because its hidden author is my friend. */
    static final String FRIEND_RANK = "(NOT p.is_anonymous AND " + FRIEND_OF_AUTHOR + ")";

    static final String IN_MY_GROUP = """
            EXISTS (SELECT 1 FROM group_members gm
                    WHERE gm.group_id = p.group_id AND gm.account_id = :me AND gm.status = 'JOINED')
            """;

    static final String NOT_BLOCKED_AUTHOR = """
            NOT EXISTS (SELECT 1 FROM blocks b
                        WHERE (b.blocker_id = :me AND b.blocked_id = p.author_id)
                           OR (b.blocker_id = p.author_id AND b.blocked_id = :me))
            """;

    static final String POST_JOINS = """
            JOIN accounts a ON a.id = p.author_id
            LEFT JOIN study_groups g ON g.id = p.group_id
            """;

    /**
     * The same rule as PostAccessPolicy.canView for a normal user (decision 7), for VISIBLE posts.
     * Like canView, even the author must still have access to an ACTIVE group, and the block check is
     * skipped for anonymous posts so hiding them never reveals who wrote them.
     */
    static final String VISIBLE_POST =
            " p.status = 'VISIBLE'"
          + " AND (p.group_id IS NULL OR (g.status = 'ACTIVE' AND (g.privacy = 'PUBLIC' OR " + IN_MY_GROUP + ")))"
          + " AND (p.author_id = :me OR (a.status = 'ACTIVE' AND (p.is_anonymous OR " + NOT_BLOCKED_AUTHOR + ")"
          + " AND (p.group_id IS NOT NULL"
          + "   OR p.visibility = 'PUBLIC'"
          + "   OR (p.visibility = 'FRIENDS' AND " + FRIEND_OF_AUTHOR + "))))";

    /** May the viewer see this profile's details? (decision 6; x is the user subquery below) */
    static final String SEES_DETAILS =
            "(x.visibility = 'PUBLIC' OR (x.visibility = 'FRIENDS' AND x.friend))";

    // ---------- users ----------

    private static final String USERS_BODY = """
            FROM (
                SELECT pr.account_id AS id,
                       norm_text(pr.full_name) AS name,
                       lower(pr.student_code) AS code,
                       pr.major_id, pr.cohort, pr.visibility,
                       EXISTS (SELECT 1 FROM friendships f
                               WHERE f.status = 'ACCEPTED'
                                 AND ((f.sender_id = :me AND f.receiver_id = pr.account_id)
                                   OR (f.sender_id = pr.account_id AND f.receiver_id = :me))) AS friend
                FROM profiles pr
                JOIN accounts a ON a.id = pr.account_id
                WHERE a.status = 'ACTIVE' AND a.role = 'USER' AND pr.account_id <> :me
                  AND NOT EXISTS (SELECT 1 FROM blocks b
                                  WHERE (b.blocker_id = :me AND b.blocked_id = pr.account_id)
                                     OR (b.blocker_id = pr.account_id AND b.blocked_id = :me))
            ) x
            WHERE (x.name LIKE norm_text(:pattern) ESCAPE '!'
                   OR (x.code = :text AND
            """ + SEES_DETAILS + """
                  ))
              AND (:majorId = -1 OR (x.major_id = :majorId AND
            """ + SEES_DETAILS + """
                  ))
              AND (:cohort = -1 OR (x.cohort = :cohort AND
            """ + SEES_DETAILS + """
                  ))
            """;

    private static final String USERS_ORDER = """
            ORDER BY x.friend DESC,
                     (x.name = norm_text(:text)) DESC,
                     (x.name LIKE norm_text(:prefix) ESCAPE '!') DESC,
                     similarity(x.name, norm_text(:text)) DESC,
                     x.id
            """;

    static final String USERS = "SELECT x.id AS id, x.friend AS friend, count(*) OVER() AS total "
            + USERS_BODY + USERS_ORDER + " LIMIT :limit OFFSET :offset";

    static final String SUGGEST_USERS = "SELECT x.id AS id "
            + USERS_BODY + USERS_ORDER + " LIMIT :limit";

    static final String COUNT_USERS = "SELECT count(*) " + USERS_BODY;

    // ---------- posts ----------

    private static final String POSTS_BODY = """
            FROM posts p
            """ + POST_JOINS + """
            WHERE
            """ + VISIBLE_POST + """
              AND p.post_type <> 'SHARE'
              AND norm_text(p.content) LIKE norm_text(:pattern) ESCAPE '!'
              AND (:courseId = -1 OR p.course_id = :courseId)
              AND (:tagId = -1 OR EXISTS (SELECT 1 FROM post_tags pt
                                          WHERE pt.post_id = p.id AND pt.tag_id = :tagId))
              AND p.created_at >= :since
            """;

    static final String POSTS = "SELECT p.id AS id, count(*) OVER() AS total "
            + POSTS_BODY + " ORDER BY " + FRIEND_RANK + " DESC, p.id DESC LIMIT :limit OFFSET :offset";

    static final String COUNT_POSTS = "SELECT count(*) " + POSTS_BODY;

    // ---------- documents ----------

    private static final String DOCUMENTS_BODY = """
            FROM post_attachments pa
            JOIN files fl ON fl.id = pa.file_id
            JOIN posts p ON p.id = pa.post_id
            """ + POST_JOINS + """
            WHERE fl.file_type = 'DOCUMENT'
              AND
            """ + VISIBLE_POST + """
              AND norm_text(fl.original_name) LIKE norm_text(:pattern) ESCAPE '!'
              AND (:courseId = -1 OR p.course_id = :courseId)
              AND p.created_at >= :since
            """;

    static final String DOCUMENTS = """
            SELECT pa.file_id AS "fileId", p.id AS "postId", count(*) OVER() AS total
            """ + DOCUMENTS_BODY + " ORDER BY " + FRIEND_RANK + " DESC, p.id DESC, pa.file_id LIMIT :limit OFFSET :offset";

    static final String COUNT_DOCUMENTS = "SELECT count(*) " + DOCUMENTS_BODY;

    // ---------- groups ----------

    private static final String GROUPS_BODY = """
            FROM study_groups g
            WHERE g.status = 'ACTIVE'
              AND norm_text(g.name) LIKE norm_text(:pattern) ESCAPE '!'
              AND (:courseId = -1 OR g.course_id = :courseId)
              AND (:majorId = -1 OR g.major_id = :majorId)
              AND (:cohort = -1 OR g.cohort = :cohort)
            """;

    private static final String GROUPS_ORDER = """
            ORDER BY EXISTS (SELECT 1 FROM group_members gm
                             WHERE gm.group_id = g.id AND gm.account_id = :me
                               AND gm.status = 'JOINED') DESC,
                     (norm_text(g.name) = norm_text(:text)) DESC,
                     (norm_text(g.name) LIKE norm_text(:prefix) ESCAPE '!') DESC,
                     similarity(norm_text(g.name), norm_text(:text)) DESC,
                     g.id DESC
            """;

    static final String GROUPS = "SELECT g.id AS id, count(*) OVER() AS total "
            + GROUPS_BODY + GROUPS_ORDER + " LIMIT :limit OFFSET :offset";

    static final String SUGGEST_GROUPS = "SELECT g.id AS id "
            + GROUPS_BODY + GROUPS_ORDER + " LIMIT :limit";

    static final String COUNT_GROUPS = "SELECT count(*) " + GROUPS_BODY;

    // ---------- keyword suggestions from my own history ----------

    static final String KEYWORDS = """
            SELECT h.keyword FROM search_histories h
            WHERE h.account_id = :me
              AND norm_text(h.keyword) LIKE norm_text(:pattern) ESCAPE '!'
            ORDER BY h.id DESC
            LIMIT 3
            """;
}
