package vn.neu.edu.social.post.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.post.entity.PollOption;

public interface PollOptionRepository extends JpaRepository<PollOption, Long> {}
