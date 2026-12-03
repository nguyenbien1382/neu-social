package vn.neu.edu.social.admin.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Report 3.5.1. newUsers counts accounts created inside [from, to]; activeUsers / lockedUsers /
 * inactiveUsers are the current status of the accounts that existed by {@code to}. from / to are the
 * effective period (filled in when the request left them out); majorId / majorName are null for "all majors".
 */
public record UserStatisticsResponse(LocalDate from, LocalDate to, Long majorId, String majorName,
                                     long newUsers, long activeUsers, long lockedUsers, long inactiveUsers,
                                     List<Monthly> monthly) {

    /** month is "YYYY-MM"; count = new accounts in that month (inside the period). */
    public record Monthly(String month, long count) {}
}
