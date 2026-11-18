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
    }

    interface MonthlyRow {
        String getMonth();
        Long getCount();
    }

    /**
     * New = created inside the period. Active / locked = the current status of accounts that existed
     * by the end of the period (there is no status history, so this is the state at report time).
     */
    @Query(value = """
            SELECT count(*) FILTER (WHERE a.created_at >= :start) AS "newUsers",
                   count(*) FILTER (WHERE a.status = 'ACTIVE')     AS "activeUsers",
                   count(*) FILTER (WHERE a.status = 'LOCKED')     AS "lockedUsers"
            FROM accounts a
            LEFT JOIN profiles p ON p.account_id = a.id
            WHERE a.role = 'USER'
              AND a.created_at < :end
              AND (:majorId = -1 OR p.major_id = :majorId)
            """, nativeQuery = true)
    UserTotalsRow userTotals(@Param("start") LocalDateTime start,
                             @Param("end") LocalDateTime end,
                             @Param("majorId") long majorId);

    /** One row per calendar month touched by the period, including months with no new users. */
    @Query(value = """
            SELECT to_char(m.month, 'YYYY-MM') AS "month",
                   (SELECT count(*) FROM accounts a
                    LEFT JOIN profiles p ON p.account_id = a.id
                    WHERE a.role = 'USER'
                      AND a.created_at >= GREATEST(m.month, CAST(:start AS timestamp))
                      AND a.created_at <  LEAST(m.month + INTERVAL '1 month', CAST(:end AS timestamp))
                      AND (:majorId = -1 OR p.major_id = :majorId)) AS "count"
            FROM generate_series(date_trunc('month', CAST(:start AS timestamp)),
                                 CAST(:end AS timestamp) - INTERVAL '1 day',
                                 INTERVAL '1 month') AS m(month)
            ORDER BY m.month
            """, nativeQuery = true)
    List<MonthlyRow> newUsersByMonth(@Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end,
                                     @Param("majorId") long majorId);

    /** "YYYY-MM-DD" of the first USER account (major filter applied), or null if there is none. */
    @Query(value = """
            SELECT to_char(min(a.created_at), 'YYYY-MM-DD')
            FROM accounts a
            LEFT JOIN profiles p ON p.account_id = a.id
            WHERE a.role = 'USER'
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
     * Deleted posts, comments and groups are not counted. documentCount = files attached to the
     * course's posts (any type). interactionCount = likes + comments + shares on those posts.
     */
    @Query(value = """
            SELECT c.id   AS "id",
                   c.code AS "code",
                   c.name AS "name",
                   (SELECT count(*) FROM posts p
                     WHERE p.course_id = c.id AND p.status <> 'DELETED') AS "postCount",
                   (SELECT count(*) FROM post_attachments pa
                      JOIN posts p ON p.id = pa.post_id
                     WHERE p.course_id = c.id AND p.status <> 'DELETED') AS "documentCount",
                   (SELECT count(*) FROM study_groups g
                     WHERE g.course_id = c.id AND g.status <> 'DELETED') AS "groupCount",
                   (SELECT count(*) FROM post_likes l
                      JOIN posts p ON p.id = l.post_id
                     WHERE p.course_id = c.id AND p.status <> 'DELETED')
                 + (SELECT count(*) FROM comments cm
                      JOIN posts p ON p.id = cm.post_id
                     WHERE p.course_id = c.id AND p.status <> 'DELETED'
                       AND cm.status <> 'DELETED')
                 + (SELECT count(*) FROM posts s
                      JOIN posts p ON p.id = s.original_post_id
                     WHERE p.course_id = c.id AND p.status <> 'DELETED'
                       AND s.status <> 'DELETED') AS "interactionCount"
            FROM courses c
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
