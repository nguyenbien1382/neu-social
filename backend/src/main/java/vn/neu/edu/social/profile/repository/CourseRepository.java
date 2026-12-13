package vn.neu.edu.social.profile.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.admin.dto.AdminCourseItem;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.profile.entity.Course;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findAllByOrderByNameAsc();
    List<Course> findByFacultyIdOrderByNameAsc(Long facultyId);
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    /**
     * Admin course table, ordered by code. :pattern matches code or name ("%%" for no filter),
     * :facultyId null means every faculty. Deleted posts and groups are not counted.
     */
    @Query(value = """
           select new vn.neu.edu.social.admin.dto.AdminCourseItem(
                  c.id, c.code, c.name, c.credits, f.id, f.name,
                  (select count(p) from Post p where p.course = c and p.status <> :deletedPost
                   and (p.groupId is null or exists (select 1 from StudyGroup pg where pg.id = p.groupId and pg.status <> :deletedGroup))),
                  (select count(g) from StudyGroup g where g.course = c and g.status <> :deletedGroup))
           from Course c join c.faculty f
           where (lower(c.code) like :pattern escape '\\' or lower(c.name) like :pattern escape '\\')
             and (:facultyId is null or f.id = :facultyId)
           order by c.code asc
           """,
           countQuery = """
           select count(c) from Course c join c.faculty f
           where (lower(c.code) like :pattern escape '\\' or lower(c.name) like :pattern escape '\\')
             and (:facultyId is null or f.id = :facultyId)
           """)
    Page<AdminCourseItem> searchForAdmin(@Param("pattern") String pattern,
                                         @Param("facultyId") Long facultyId,
                                         @Param("deletedPost") PostStatus deletedPost,
                                         @Param("deletedGroup") GroupStatus deletedGroup,
                                         Pageable pageable);
}
