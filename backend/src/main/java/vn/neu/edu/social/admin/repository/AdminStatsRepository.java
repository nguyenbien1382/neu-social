package vn.neu.edu.social.admin.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import vn.neu.edu.social.admin.entity.AdminLog;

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
              (SELECT count(*) FROM posts WHERE status = 'VISIBLE')                     AS "visiblePosts",
              (SELECT count(*) FROM posts WHERE status = 'HIDDEN')                      AS "hiddenPosts",
              (SELECT count(*) FROM comments WHERE status = 'VISIBLE')                  AS "comments",
              (SELECT count(*) FROM study_groups WHERE status = 'ACTIVE')               AS "activeGroups",
              (SELECT count(*) FROM study_groups WHERE status = 'LOCKED')               AS "lockedGroups",
              (SELECT count(*) FROM reports WHERE status = 'PENDING')                   AS "pendingReports",
              (SELECT count(*) FROM reports WHERE status <> 'PENDING')                  AS "handledReports"
            """, nativeQuery = true)
    TotalsRow totals();

    /** One row per day for the last 14 days, including days with no activity. */
    @Query(value = """
            SELECT to_char(d.day, 'YYYY-MM-DD') AS "day",
                   (SELECT count(*) FROM accounts a
                     WHERE a.role = 'USER' AND a.created_at >= d.day
                       AND a.created_at < d.day + INTERVAL '1 day') AS "newUsers",
                   (SELECT count(*) FROM posts p
                     WHERE p.status <> 'DELETED' AND p.created_at >= d.day
                       AND p.created_at < d.day + INTERVAL '1 day') AS "newPosts",
                   (SELECT count(*) FROM reports r
                     WHERE r.created_at >= d.day
                       AND r.created_at < d.day + INTERVAL '1 day') AS "newReports"
            FROM generate_series(CURRENT_DATE - 13, CURRENT_DATE, INTERVAL '1 day') AS d(day)
            ORDER BY d.day
            """, nativeQuery = true)
    List<DailyRow> daily();
}
