package vn.neu.edu.social.group.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;

import java.util.Collection;

public interface StudyGroupRepository extends JpaRepository<StudyGroup, Long> {

    @Query("""
           select g from StudyGroup g
           where g.status = :status
             and lower(g.name) like :pattern escape '\\'
             and (:courseId is null or g.course.id = :courseId)
             and (:majorId is null or g.major.id = :majorId)
             and (:cohort is null or g.cohort = :cohort)
           order by g.id desc
           """)
    Page<StudyGroup> discover(@Param("status") GroupStatus status,
                              @Param("pattern") String pattern,
                              @Param("courseId") Long courseId,
                              @Param("majorId") Long majorId,
                              @Param("cohort") Short cohort,
                              Pageable pageable);

    @Query("""
           select g from StudyGroup g, GroupMember m
           where m.id.groupId = g.id and m.id.accountId = :me
             and m.status = :memberStatus and g.status = :status
           order by m.joinedAt desc
           """)
    Page<StudyGroup> findMine(@Param("me") Long me,
                              @Param("memberStatus") MemberStatus memberStatus,
                              @Param("status") GroupStatus status,
                              Pageable pageable);

    @Query("""
           select g from StudyGroup g
           where g.status in :statuses and lower(g.name) like :pattern escape '\\'
           order by g.id desc
           """)
    Page<StudyGroup> searchForAdmin(@Param("statuses") Collection<GroupStatus> statuses,
                                    @Param("pattern") String pattern, Pageable pageable);
}
