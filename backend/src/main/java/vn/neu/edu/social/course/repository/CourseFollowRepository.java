package vn.neu.edu.social.course.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.course.entity.CourseFollow;
import vn.neu.edu.social.profile.entity.Course;

import java.util.Collection;
import java.util.List;

public interface CourseFollowRepository extends JpaRepository<CourseFollow, CourseFollow.Id> {

    long countByIdCourseId(Long courseId);

    @Query("""
           select f.id.courseId as id, count(f) as total from CourseFollow f
           where f.id.courseId in :ids group by f.id.courseId
           """)
    List<IdCount> countByCourseIds(@Param("ids") Collection<Long> ids);

    @Query("select f.id.courseId from CourseFollow f where f.id.accountId = :me and f.id.courseId in :ids")
    List<Long> findFollowedIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);

    @Query("""
           select c from Course c, CourseFollow f
           where f.id.courseId = c.id and f.id.accountId = :me
           order by c.code asc
           """)
    List<Course> findFollowedCourses(@Param("me") Long me);

    /**
     * Course catalogue for students. :pattern matches code or name ("%" for all); :facultyId null = every
     * faculty; :followedOnly true = only the courses :me follows.
     */
    @Query(value = """
           select c from Course c join c.faculty fa
           where (lower(c.code) like :pattern escape '\\' or lower(c.name) like :pattern escape '\\')
             and (:facultyId is null or fa.id = :facultyId)
             and (:followedOnly = false or exists (select 1 from CourseFollow f
                                                   where f.id.courseId = c.id and f.id.accountId = :me))
           order by c.code asc
           """,
           countQuery = """
           select count(c) from Course c join c.faculty fa
           where (lower(c.code) like :pattern escape '\\' or lower(c.name) like :pattern escape '\\')
             and (:facultyId is null or fa.id = :facultyId)
             and (:followedOnly = false or exists (select 1 from CourseFollow f
                                                   where f.id.courseId = c.id and f.id.accountId = :me))
           """)
    Page<Course> browse(@Param("me") Long me, @Param("pattern") String pattern, @Param("facultyId") Long facultyId,
                        @Param("followedOnly") boolean followedOnly, Pageable pageable);
}
