package vn.neu.edu.social.group.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.group.entity.GroupInvite;
import vn.neu.edu.social.group.entity.GroupStatus;

import java.util.Collection;
import java.util.List;

public interface GroupInviteRepository extends JpaRepository<GroupInvite, GroupInvite.Id> {

    @Modifying
    @Query("""
           delete from GroupInvite i
           where (i.inviterId = :a and i.id.inviteeId = :b)
              or (i.inviterId = :b and i.id.inviteeId = :a)
           """)
    int deleteBetween(@Param("a") Long a, @Param("b") Long b);

    List<GroupInvite> findByIdInviteeIdAndIdGroupIdIn(Long inviteeId, Collection<Long> groupIds);

    List<GroupInvite> findByIdGroupIdAndIdInviteeIdIn(Long groupId, Collection<Long> inviteeIds);

    /** Invitations waiting for me, to groups that still exist, newest first. */
    @Query(value = """
           select i from GroupInvite i, StudyGroup g
           where g.id = i.id.groupId and i.id.inviteeId = :me and g.status = :active
           order by i.createdAt desc
           """,
           countQuery = """
           select count(i) from GroupInvite i, StudyGroup g
           where g.id = i.id.groupId and i.id.inviteeId = :me and g.status = :active
           """)
    Page<GroupInvite> findMine(@Param("me") Long me, @Param("active") GroupStatus active, Pageable pageable);
}
