package vn.neu.edu.social.admin.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.admin.entity.AdminLog;

/**
 * "Is this catalogue entry still used?" before an admin deletes it. Deleted posts and groups count too:
 * their rows still point at the entry (and the database would refuse the delete).
 */
public interface CatalogUsageRepository extends Repository<AdminLog, Long> {

    @Query(value = """
            SELECT (SELECT count(*) FROM majors WHERE faculty_id = :id)
                 + (SELECT count(*) FROM courses WHERE faculty_id = :id)
            """, nativeQuery = true)
    long facultyUsage(@Param("id") Long id);

    @Query(value = """
            SELECT (SELECT count(*) FROM profiles WHERE major_id = :id)
                 + (SELECT count(*) FROM study_groups WHERE major_id = :id)
            """, nativeQuery = true)
    long majorUsage(@Param("id") Long id);

    @Query(value = """
            SELECT (SELECT count(*) FROM posts WHERE course_id = :id)
                 + (SELECT count(*) FROM study_groups WHERE course_id = :id)
            """, nativeQuery = true)
    long courseUsage(@Param("id") Long id);

    @Query(value = "SELECT count(*) FROM post_tags WHERE tag_id = :id", nativeQuery = true)
    long tagUsage(@Param("id") Long id);
}
