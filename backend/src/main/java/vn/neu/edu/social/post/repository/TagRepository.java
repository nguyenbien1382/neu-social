package vn.neu.edu.social.post.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.post.entity.Tag;

import java.util.List;

public interface TagRepository extends JpaRepository<Tag, Long> {
    List<Tag> findAllByOrderByNameAsc();
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
