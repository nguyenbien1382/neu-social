package vn.neu.edu.social.profile.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.profile.entity.Major;

import java.util.List;

public interface MajorRepository extends JpaRepository<Major, Long> {
    List<Major> findAllByOrderByNameAsc();
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
