package vn.neu.edu.social.admin.dto;

import java.util.List;

/**
 * Report 3.5.2. Items are sorted by postCount, highest first (ties by course code); the frontend
 * adds the total row. documentCount = files attached to the course's posts;
 * interactionCount = likes + comments + shares on those posts.
 */
public record CourseStatisticsResponse(List<Item> items) {

    public record Item(Long id, String code, String name, long postCount, long documentCount,
                       long groupCount, long interactionCount) {}
}
