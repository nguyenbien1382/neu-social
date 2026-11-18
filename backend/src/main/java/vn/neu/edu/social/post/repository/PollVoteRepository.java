package vn.neu.edu.social.post.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.post.entity.PollVote;

public interface PollVoteRepository extends JpaRepository<PollVote, PollVote.Id> {}
