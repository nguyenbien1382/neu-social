package vn.neu.edu.social.admin.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.admin.entity.AdminLog;

import java.time.LocalDate;
import java.util.List;

/** Read-only dashboard numbers. The entity type is only there because Spring Data requires one. */
public interface AdminStatsRepository extends Repository<AdminLog, Long> {

    interface TotalsRow {
        Long getActiveUsers();
        Long getLockedUsers();
        Long getVisiblePosts();
        Long getHiddenPosts();
        Long getComments();
        Long getActiveGroups();
        Long getLockedGroups();
        Long getPendingReports();
        Long getHandledReports();
    }

    interface DailyRow {
        String getDay();
        Long getNewUsers();
        Long getNewPosts();
        Long getNewReports();
    }

    @Query(value = """
            SELECT
              (SELECT count(*) FROM accounts WHERE role = 'USER' AND status = 'ACTIVE') AS "activeUsers",
              (SELECT count(*) FROM accounts WHERE role = 'USER' AND status = 'LOCKED') AS "lockedUsers",
              (SELECT count(*) FROM posts p LEFT JOIN study_groups g ON g.id = p.group_id
               WHERE p.status = 'VISIBLE' AND (p.group_id IS NULL OR g.status <> 'DELETED')) AS "visiblePosts",
              (SELECT count(*) FROM posts p LEFT JOIN study_groups g ON g.id = p.group_id
               WHERE p.status = 'HIDDEN' AND (p.group_id IS NULL OR g.status <> 'DELETED'))  AS "hiddenPosts",
              (SELECT count(*) FROM comments c
               JOIN posts p ON p.id = c.post_id
               LEFT JOIN study_groups g ON g.id = p.group_id
               WHERE c.status = 'VISIBLE' AND p.status <> 'DELETED'
                 AND (p.group_id IS NULL OR g.status <> 'DELETED'))                     AS "comments",
              (SELECT count(*) FROM study_groups WHERE status = 'ACTIVE')               AS "activeGroups",
              (SELECT count(*) FROM study_groups WHERE status = 'LOCKED')               AS "lockedGroups",
              (SELECT count(*) FROM reports WHERE status = 'PENDING')                   AS "pendingReports",
              (SELECT count(*) FROM reports WHERE status <> 'PENDING')                  AS "handledReports"
            """, nativeQuery = true)
    TotalsRow totals();

    /** One row per day for the last 14 days (anchored on JVM local date), single-pass aggregation. */
    @Query(value = """
            WITH days AS (
                SELECT generate_series(CAST(:today AS date) - 13, CAST(:today AS date), INTERVAL '1 day') AS day
            ),
            u AS (
                SELECT date_trunc('day', created_at) AS day, count(*) AS cnt
                FROM accounts
                WHERE role = 'USER' AND status <> 'DELETED'
                  AND created_at >= CAST(:today AS date) - 13
                  AND created_at < CAST(:today AS date) + INTERVAL '1 day'
                GROUP BY 1
            ),
            p AS (
                SELECT date_trunc('day', p.created_at) AS day, count(*) AS cnt
                FROM posts p
                LEFT JOIN study_groups g ON g.id = p.group_id
                WHERE p.status <> 'DELETED'
                  AND (p.group_id IS NULL OR g.status <> 'DELETED')
                  AND p.created_at >= CAST(:today AS date) - 13
                  AND p.created_at < CAST(:today AS date) + INTERVAL '1 day'
                GROUP BY 1
            ),
            r AS (
                SELECT date_trunc('day', created_at) AS day, count(*) AS cnt
                FROM reports
                WHERE created_at >= CAST(:today AS date) - 13
                  AND created_at < CAST(:today AS date) + INTERVAL '1 day'
                GROUP BY 1
            )
            SELECT to_char(d.day, 'YYYY-MM-DD') AS "day",
                   coalesce(u.cnt, 0) AS "newUsers",
                   coalesce(p.cnt, 0) AS "newPosts",
                   coalesce(r.cnt, 0) AS "newReports"
            FROM days d
            LEFT JOIN u ON u.day = d.day
            LEFT JOIN p ON p.day = d.day
            LEFT JOIN r ON r.day = d.day
            ORDER BY d.day
            """, nativeQuery = true)
    List<DailyRow> daily(@Param("today") LocalDate today);
}
