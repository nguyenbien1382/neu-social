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
    @Query(value = "INSERT INTO group_invites (group_id, invitee_id, inviter_id) VALUES (:groupId, :inviteeId, :inviterId) ON CONFLICT (group_id, invitee_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("groupId") Long groupId, @Param("inviteeId") Long inviteeId,
                     @Param("inviterId") Long inviterId);

    @Modifying
    @Query("delete from GroupInvite i where i.id = :id")
    int deleteIfExists(@Param("id") GroupInvite.Id id);

    @Modifying
    @Query("delete from GroupInvite i where i.id.groupId = :groupId")
    int deleteByGroupId(@Param("groupId") Long groupId);

    @Modifying
    @Query("delete from GroupInvite i where i.id.groupId = :groupId and i.inviterId = :inviterId")
    int deleteByGroupIdAndInviterId(@Param("groupId") Long groupId, @Param("inviterId") Long inviterId);

    @Modifying
    @Query("""
           delete from GroupInvite i
           where (i.inviterId = :a and i.id.inviteeId = :b)
              or (i.inviterId = :b and i.id.inviteeId = :a)
           """)
    int deleteBetween(@Param("a") Long a, @Param("b") Long b);

    List<GroupInvite> findByIdInviteeIdAndIdGroupIdIn(Long inviteeId, Collection<Long> groupIds);

    List<GroupInvite> findByIdGroupIdAndIdInviteeIdIn(Long groupId, Collection<Long> inviteeIds);

    /**
     * Invitations waiting for me, to active groups where I am neither a member/pending requester
     * nor banned, and the inviter is still an active joined member.
     */
    @Query(value = """
           select i from GroupInvite i, StudyGroup g
           where g.id = i.id.groupId and i.id.inviteeId = :me and g.status = :active
             and not exists (select 1 from GroupMember m
                             where m.id.groupId = g.id and m.id.accountId = :me)
             and not exists (select 1 from GroupBan b
                             where b.id.groupId = g.id and b.id.accountId = :me)
             and exists (select 1 from GroupMember im
                         where im.id.groupId = g.id and im.id.accountId = i.inviterId
                           and im.status = vn.neu.edu.social.group.entity.MemberStatus.JOINED)
             and exists (select 1 from Account a
                         where a.id = i.inviterId
                           and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           order by i.createdAt desc
           """,
           countQuery = """
           select count(i) from GroupInvite i, StudyGroup g
           where g.id = i.id.groupId and i.id.inviteeId = :me and g.status = :active
             and not exists (select 1 from GroupMember m
                             where m.id.groupId = g.id and m.id.accountId = :me)
             and not exists (select 1 from GroupBan b
                             where b.id.groupId = g.id and b.id.accountId = :me)
             and exists (select 1 from GroupMember im
                         where im.id.groupId = g.id and im.id.accountId = i.inviterId
                           and im.status = vn.neu.edu.social.group.entity.MemberStatus.JOINED)
             and exists (select 1 from Account a
                         where a.id = i.inviterId
                           and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    Page<GroupInvite> findMine(@Param("me") Long me, @Param("active") GroupStatus active, Pageable pageable);
}
