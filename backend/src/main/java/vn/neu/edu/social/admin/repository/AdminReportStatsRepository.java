package vn.neu.edu.social.admin.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.admin.entity.AdminLog;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only numbers for the statistics reports (thesis 3.5). The entity type is only there because
 * Spring Data requires one. Every period is half open: [start, end).
 * {@code majorId = -1} means "every major" (avoids binding an untyped null in a native query).
 */
public interface AdminReportStatsRepository extends Repository<AdminLog, Long> {

    // ---------- 3.5.1 users ----------

    interface UserTotalsRow {
        Long getNewUsers();
        Long getActiveUsers();
        Long getLockedUsers();
        Long getInactiveUsers();
    }

    interface MonthlyRow {
        String getMonth();
        Long getCount();
    }

    /**
     * New = created inside the period. Active / locked / inactive = the current status of accounts that
     * existed by the end of the period (there is no status history, so this is the state at report time).
     */
    @Query(value = """
            SELECT count(*) FILTER (WHERE a.created_at >= :start) AS "newUsers",
                   count(*) FILTER (WHERE a.status = 'ACTIVE')     AS "activeUsers",
                   count(*) FILTER (WHERE a.status = 'LOCKED')     AS "lockedUsers",
                   count(*) FILTER (WHERE a.status = 'INACTIVE')   AS "inactiveUsers"
            FROM accounts a
            LEFT JOIN profiles p ON p.account_id = a.id
            WHERE a.role = 'USER'
              AND a.status <> 'DELETED'
              AND a.created_at < :end
              AND (:majorId = -1 OR p.major_id = :majorId)
            """, nativeQuery = true)
    UserTotalsRow userTotals(@Param("start") LocalDateTime start,
                             @Param("end") LocalDateTime end,
                             @Param("majorId") long majorId);

    /** One row per calendar month touched by the period, single-pass aggregation. */
    @Query(value = """
            WITH months AS (
                SELECT generate_series(date_trunc('month', CAST(:start AS timestamp)),
                                       CAST(:end AS timestamp) - INTERVAL '1 day',
                                       INTERVAL '1 month') AS month
            ),
            counts AS (
                SELECT date_trunc('month', a.created_at) AS month, count(*) AS cnt
                FROM accounts a
                LEFT JOIN profiles p ON p.account_id = a.id
                WHERE a.role = 'USER'
                  AND a.status <> 'DELETED'
                  AND a.created_at >= CAST(:start AS timestamp)
                  AND a.created_at <  CAST(:end AS timestamp)
                  AND (:majorId = -1 OR p.major_id = :majorId)
                GROUP BY 1
            )
            SELECT to_char(m.month, 'YYYY-MM') AS "month",
                   coalesce(c.cnt, 0)          AS "count"
            FROM months m
            LEFT JOIN counts c ON c.month = m.month
            ORDER BY m.month
            """, nativeQuery = true)
    List<MonthlyRow> newUsersByMonth(@Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end,
                                     @Param("majorId") long majorId);

    /** "YYYY-MM-DD" of the first non-deleted USER account (major filter applied), or null if there is none. */
    @Query(value = """
            SELECT to_char(min(a.created_at), 'YYYY-MM-DD')
            FROM accounts a
            LEFT JOIN profiles p ON p.account_id = a.id
            WHERE a.role = 'USER'
              AND a.status <> 'DELETED'
              AND (:majorId = -1 OR p.major_id = :majorId)
            """, nativeQuery = true)
    String firstUserDay(@Param("majorId") long majorId);

    // ---------- 3.5.2 courses ----------

    interface CourseRow {
        Long getId();
        String getCode();
        String getName();
        Long getPostCount();
        Long getDocumentCount();
        Long getGroupCount();
        Long getInteractionCount();
    }

    /**
     * Deleted posts, comments and groups are not counted. documentCount = DOCUMENT files attached to the
     * course's posts. interactionCount = likes + comments + shares on those posts. Single-pass CTEs.
     */
    @Query(value = """
            WITH live_posts AS (
                SELECT p.id, p.course_id
                FROM posts p
                LEFT JOIN study_groups g ON g.id = p.group_id
                WHERE p.course_id IS NOT NULL
                  AND p.status <> 'DELETED'
                  AND (p.group_id IS NULL OR g.status <> 'DELETED')
            ),
            pc AS (
                SELECT course_id, count(*) AS cnt FROM live_posts
                GROUP BY course_id
            ),
            dc AS (
                SELECT p.course_id, count(*) AS cnt
                FROM post_attachments pa
                JOIN files fl ON fl.id = pa.file_id AND fl.file_type = 'DOCUMENT'
                JOIN live_posts p ON p.id = pa.post_id
                GROUP BY p.course_id
            ),
            gc AS (
                SELECT course_id, count(*) AS cnt FROM study_groups
                WHERE course_id IS NOT NULL AND status <> 'DELETED'
                GROUP BY course_id
            ),
            lc AS (
                SELECT p.course_id, count(*) AS cnt
                FROM post_likes l JOIN live_posts p ON p.id = l.post_id
                GROUP BY p.course_id
            ),
            cc AS (
                SELECT p.course_id, count(*) AS cnt
                FROM comments cm JOIN live_posts p ON p.id = cm.post_id
                WHERE cm.status <> 'DELETED'
                GROUP BY p.course_id
            ),
            sc AS (
                SELECT p.course_id, count(*) AS cnt
                FROM posts s
                LEFT JOIN study_groups sg ON sg.id = s.group_id
                JOIN live_posts p ON p.id = s.original_post_id
                WHERE s.status <> 'DELETED'
                  AND (s.group_id IS NULL OR sg.status <> 'DELETED')
                GROUP BY p.course_id
            )
            SELECT c.id   AS "id",
                   c.code AS "code",
                   c.name AS "name",
                   coalesce(pc.cnt, 0) AS "postCount",
                   coalesce(dc.cnt, 0) AS "documentCount",
                   coalesce(gc.cnt, 0) AS "groupCount",
                   coalesce(lc.cnt, 0) + coalesce(cc.cnt, 0) + coalesce(sc.cnt, 0) AS "interactionCount"
            FROM courses c
            LEFT JOIN pc ON pc.course_id = c.id
            LEFT JOIN dc ON dc.course_id = c.id
            LEFT JOIN gc ON gc.course_id = c.id
            LEFT JOIN lc ON lc.course_id = c.id
            LEFT JOIN cc ON cc.course_id = c.id
            LEFT JOIN sc ON sc.course_id = c.id
            ORDER BY "postCount" DESC, c.code ASC
            """, nativeQuery = true)
    List<CourseRow> courseActivity();

    // ---------- 3.5.3 violations ----------

    interface ReportTotalsRow {
        Long getTotal();
        Long getResolved();
        Long getRejected();
        Long getPending();
    }

    interface ReasonRow {
        String getReason();
        Long getTotal();
        Long getResolved();
        Long getRejected();
        Long getPending();
    }

    interface ActionRow {
        String getAction();
        Long getTotal();
    }

    /** Reports received in the period, by their current status. */
    @Query(value = """
            SELECT count(*)                                     AS "total",
                   count(*) FILTER (WHERE status = 'RESOLVED') AS "resolved",
                   count(*) FILTER (WHERE status = 'REJECTED') AS "rejected",
                   count(*) FILTER (WHERE status = 'PENDING')  AS "pending"
            FROM reports
            WHERE created_at >= :start AND created_at < :end
            """, nativeQuery = true)
    ReportTotalsRow reportTotals(@Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end);

    @Query(value = """
            SELECT reason                                       AS "reason",
                   count(*)                                     AS "total",
                   count(*) FILTER (WHERE status = 'RESOLVED') AS "resolved",
                   count(*) FILTER (WHERE status = 'REJECTED') AS "rejected",
                   count(*) FILTER (WHERE status = 'PENDING')  AS "pending"
            FROM reports
            WHERE created_at >= :start AND created_at < :end
            GROUP BY reason
            """, nativeQuery = true)
    List<ReasonRow> reportsByReason(@Param("start") LocalDateTime start,
                                    @Param("end") LocalDateTime end);

    /**
     * Measures applied while handling reports received in the period. A handling logs each measure
     * once against the report that was handled (other pending reports on the same target are closed
     * with it but carry no log), so this counts handling decisions, not closed reports.
     */
    @Query(value = """
            SELECT l.action AS "action", count(DISTINCT l.report_id) AS "total"
            FROM admin_logs l
            JOIN reports r ON r.id = l.report_id
            WHERE r.created_at >= :start AND r.created_at < :end
              AND l.action IN ('HIDE_POST', 'HIDE_COMMENT', 'HIDE_MESSAGE', 'WARN_USER', 'SUSPEND_ACCOUNT',
                               'LOCK_ACCOUNT', 'LOCK_GROUP')
            GROUP BY l.action
            """, nativeQuery = true)
    List<ActionRow> measuresByAction(@Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end);
}
