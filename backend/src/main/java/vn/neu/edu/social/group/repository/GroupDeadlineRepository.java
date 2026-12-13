package vn.neu.edu.social.group.repository;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.group.entity.GroupDeadline;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;

import java.time.LocalDateTime;
import java.util.List;

public interface GroupDeadlineRepository extends JpaRepository<GroupDeadline, Long> {

    /** A group's upcoming deadlines due at or after :from, soonest first (capped to 50). */
    List<GroupDeadline> findTop50ByGroupIdAndDueAtGreaterThanEqualOrderByDueAtAsc(Long groupId, LocalDateTime from);

    /** Deadlines already past, most recent first (the "Đã qua" list). */
    List<GroupDeadline> findTop20ByGroupIdAndDueAtBeforeOrderByDueAtDesc(Long groupId, LocalDateTime before);

    /** My coming deadlines across every active group I joined, soonest first. */
    @Query("""
           select d from GroupDeadline d, GroupMember m, StudyGroup g
           where m.id.groupId = d.groupId and m.id.accountId = :me and m.status = :joined
             and g.id = d.groupId and g.status = :active
             and d.dueAt > :from and d.dueAt <= :until
           order by d.dueAt asc
           """)
    List<GroupDeadline> findUpcomingForMember(@Param("me") Long me, @Param("joined") MemberStatus joined,
                                              @Param("active") GroupStatus active,
                                              @Param("from") LocalDateTime from, @Param("until") LocalDateTime until,
                                              Limit limit);
}
