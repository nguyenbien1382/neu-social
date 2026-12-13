package vn.neu.edu.social.group.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.GroupMemberId;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.MemberStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMemberId> {

    @Query("""
           select m.id.groupId as id, count(m) as total
           from GroupMember m
           where m.id.groupId in :ids and m.status = :status
             and exists (select 1 from Account a where a.id = m.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           group by m.id.groupId
           """)
    List<IdCount> countByGroupIds(@Param("ids") Collection<Long> ids, @Param("status") MemberStatus status);

    List<GroupMember> findByIdAccountIdAndIdGroupIdIn(Long accountId, Collection<Long> groupIds);

    List<GroupMember> findByIdGroupIdInAndRole(Collection<Long> groupIds, GroupRole role);

    List<GroupMember> findByIdGroupIdAndStatus(Long groupId, MemberStatus status);

    Page<GroupMember> findByIdGroupIdAndStatus(Long groupId, MemberStatus status, Pageable pageable);

    @Query(value = """
           select m from GroupMember m
           where m.id.groupId = :groupId and m.status = :status
             and exists (select 1 from Account a where a.id = m.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """,
           countQuery = """
           select count(m) from GroupMember m
           where m.id.groupId = :groupId and m.status = :status
             and exists (select 1 from Account a where a.id = m.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    Page<GroupMember> findActiveByGroupIdAndStatus(@Param("groupId") Long groupId,
                                                   @Param("status") MemberStatus status,
                                                   Pageable pageable);

    List<GroupMember> findByIdAccountIdAndRole(Long accountId, GroupRole role);

    long countByIdGroupIdAndStatus(Long groupId, MemberStatus status);

    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('group_member:' || CAST(:groupId AS TEXT) || ':' || CAST(:accountId AS TEXT)))",
           nativeQuery = true)
    void lockMember(@Param("groupId") long groupId, @Param("accountId") long accountId);

    @Query("""
           select count(m) from GroupMember m
           where m.id.groupId = :groupId and m.status = :status
             and exists (select 1 from Account a where a.id = m.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    long countActiveByGroupIdAndStatus(@Param("groupId") Long groupId, @Param("status") MemberStatus status);

    @Query("""
           select m from GroupMember m
           where m.id.groupId = :groupId and m.status = vn.neu.edu.social.group.entity.MemberStatus.JOINED
             and m.id.accountId <> :excludeAccountId
             and exists (select 1 from Account a where a.id = m.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           order by case when m.role = vn.neu.edu.social.group.entity.GroupRole.MODERATOR then 0 else 1 end asc,
                    m.joinedAt asc
           """)
    List<GroupMember> findActiveSuccessors(@Param("groupId") Long groupId,
                                           @Param("excludeAccountId") Long excludeAccountId);

    /** Joined owner and moderators of a group: the people told about join requests. */
    @Query("""
           select m.id.accountId from GroupMember m
           where m.id.groupId = :groupId and m.status = :joined and m.role in :roles
           """)
    List<Long> findAccountIdsByRoles(@Param("groupId") Long groupId, @Param("joined") MemberStatus joined,
                                     @Param("roles") Collection<GroupRole> roles);

    @Query("""
           select m.id.accountId from GroupMember m
           where m.id.groupId = :groupId and m.status = :status
             and exists (select 1 from Account a where a.id = m.id.accountId
                         and a.status = vn.neu.edu.social.auth.entity.AccountStatus.ACTIVE)
           """)
    List<Long> findAccountIds(@Param("groupId") Long groupId, @Param("status") MemberStatus status);

    @Query("select m.id.accountId from GroupMember m where m.id.groupId = :groupId and m.role = :role")
    Optional<Long> findAccountIdByGroupAndRole(@Param("groupId") Long groupId, @Param("role") GroupRole role);
}
