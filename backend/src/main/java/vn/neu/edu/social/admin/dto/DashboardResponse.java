package vn.neu.edu.social.admin.dto;

import java.util.List;

public record DashboardResponse(Totals totals, List<Daily> daily) {

    public record Totals(long activeUsers, long lockedUsers, long visiblePosts, long hiddenPosts,
                         long comments, long activeGroups, long lockedGroups,
                         long pendingReports, long handledReports) {}

    public record Daily(String day, long newUsers, long newPosts, long newReports) {}
}
