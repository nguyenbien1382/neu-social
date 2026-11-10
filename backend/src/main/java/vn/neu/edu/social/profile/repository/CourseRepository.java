package vn.neu.edu.social.profile.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.profile.entity.Course;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findAllByOrderByNameAsc();
    List<Course> findByFacultyIdOrderByNameAsc(Long facultyId);
}
