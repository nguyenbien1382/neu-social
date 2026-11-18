package vn.neu.edu.social.course.dto;

import vn.neu.edu.social.profile.dto.LookupItem;

/** A course card or the header of a course page. postCount counts visible posts of any visibility. */
public record CourseResponse(Long id, String code, String name, Short credits, LookupItem faculty,
                             long followerCount, long postCount, long groupCount, boolean followedByMe) {}
