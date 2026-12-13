package vn.neu.edu.social.group.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.group.entity.GroupBan;
import vn.neu.edu.social.group.entity.GroupMemberId;

import java.util.Collection;
import java.util.List;

public interface GroupBanRepository extends JpaRepository<GroupBan, GroupMemberId> {

    Page<GroupBan> findByIdGroupIdOrderByCreatedAtDesc(Long groupId, Pageable pageable);

    List<GroupBan> findByIdGroupIdAndIdAccountIdIn(Long groupId, Collection<Long> accountIds);

    @Modifying
    @Query("delete from GroupBan b where b.id = :id")
    int deleteIfExists(@Param("id") GroupMemberId id);
}
