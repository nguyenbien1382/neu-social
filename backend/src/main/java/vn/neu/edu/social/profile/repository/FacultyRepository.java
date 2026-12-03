package vn.neu.edu.social.profile.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.profile.entity.Faculty;

import java.util.List;

public interface FacultyRepository extends JpaRepository<Faculty, Long> {
    List<Faculty> findAllByOrderByNameAsc();
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
