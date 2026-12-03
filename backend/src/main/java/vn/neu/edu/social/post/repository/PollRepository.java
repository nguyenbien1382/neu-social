package vn.neu.edu.social.post.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.post.entity.Poll;
import vn.neu.edu.social.post.entity.PollOption;
import vn.neu.edu.social.post.entity.PollVote;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Polls, their options and votes, read in a few grouped queries per page of posts. */
public interface PollRepository extends JpaRepository<Poll, Long> {

    List<Poll> findByPostIdIn(Collection<Long> postIds);

    Optional<Poll> findByPostId(Long postId);

    @Query("select o from PollOption o where o.pollId in :pollIds order by o.position asc")
    List<PollOption> findOptions(@Param("pollIds") Collection<Long> pollIds);

    @Query("""
           select v.id.optionId as id, count(v) as total from PollVote v
           where v.pollId in :pollIds group by v.id.optionId
           """)
    List<IdCount> countVotesByOption(@Param("pollIds") Collection<Long> pollIds);

    /** Number of different people who voted, per poll. */
    @Query("""
           select v.pollId as id, count(distinct v.id.accountId) as total from PollVote v
           where v.pollId in :pollIds group by v.pollId
           """)
    List<IdCount> countVoters(@Param("pollIds") Collection<Long> pollIds);

    @Query("select v.id.optionId from PollVote v where v.pollId in :pollIds and v.id.accountId = :me")
    List<Long> findMyOptionIds(@Param("pollIds") Collection<Long> pollIds, @Param("me") Long me);

    @Modifying
    @Query("delete from PollVote v where v.pollId = :pollId and v.id.accountId = :me")
    int deleteMyVotes(@Param("pollId") Long pollId, @Param("me") Long me);

    /** Transaction-scoped advisory lock serializing votes per (poll, account) so single-choice polls stay consistent. */
    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('poll:' || CAST(:pollId AS TEXT) || ':' || CAST(:accountId AS TEXT)))",
           nativeQuery = true)
    void lockVoter(@Param("pollId") long pollId, @Param("accountId") long accountId);

    @Query("select o from PollOption o where o.pollId = :pollId")
    List<PollOption> findOptionsOf(@Param("pollId") Long pollId);
}
