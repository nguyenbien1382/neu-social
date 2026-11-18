package vn.neu.edu.social.admin.dto;

/** One row of the admin course table. Counts skip deleted posts and groups. */
public record AdminCourseItem(Long id, String code, String name, Short credits,
                              Faculty faculty, long postCount, long groupCount) {

    public record Faculty(Long id, String name) {}

    /** Used by the JPQL constructor expression in CourseRepository.searchForAdmin. */
    public AdminCourseItem(Long id, String code, String name, Short credits,
                           Long facultyId, String facultyName, long postCount, long groupCount) {
        this(id, code, name, credits, new Faculty(facultyId, facultyName), postCount, groupCount);
    }
}
