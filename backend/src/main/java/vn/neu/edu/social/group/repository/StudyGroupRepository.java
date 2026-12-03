package vn.neu.edu.social.group.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.group.entity.GroupStatus;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;

import vn.neu.edu.social.common.IdCount;

import java.util.Collection;
import java.util.List;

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

    /**
     * Groups to suggest: active, not joined, requested or banned from. Ranked by a followed course, my
     * major and cohort, and how many of my friends are in it; then by size.
     */
    @Query(value = """
           SELECT g.id FROM study_groups g
           LEFT JOIN profiles me ON me.account_id = :me
           WHERE g.status = 'ACTIVE'
             AND NOT EXISTS (SELECT 1 FROM group_members gm WHERE gm.group_id = g.id AND gm.account_id = :me)
             AND NOT EXISTS (SELECT 1 FROM group_bans gb WHERE gb.group_id = g.id AND gb.account_id = :me)
           ORDER BY (CASE WHEN g.course_id IS NOT NULL AND EXISTS (SELECT 1 FROM course_follows cf
                            WHERE cf.account_id = :me AND cf.course_id = g.course_id) THEN 4 ELSE 0 END
                   + CASE WHEN me.major_id IS NOT NULL AND g.major_id = me.major_id THEN 2 ELSE 0 END
                   + CASE WHEN me.cohort IS NOT NULL AND g.cohort = me.cohort THEN 1 ELSE 0 END
                   + (SELECT count(*) FROM group_members fm
                      JOIN accounts fa ON fa.id = fm.account_id AND fa.status = 'ACTIVE'
                      WHERE fm.group_id = g.id AND fm.status = 'JOINED'
                        AND fm.account_id IN (SELECT CASE WHEN f.sender_id = :me THEN f.receiver_id ELSE f.sender_id END
                                              FROM friendships f
                                              WHERE f.status = 'ACCEPTED' AND (f.sender_id = :me OR f.receiver_id = :me)
                                                AND NOT EXISTS (SELECT 1 FROM blocks b
                                                                WHERE (b.blocker_id = f.sender_id AND b.blocked_id = f.receiver_id)
                                                                   OR (b.blocker_id = f.receiver_id AND b.blocked_id = f.sender_id))))
                    ) DESC,
                    (SELECT count(*) FROM group_members c WHERE c.group_id = g.id AND c.status = 'JOINED') DESC,
                    g.id DESC
           LIMIT :limit
           """, nativeQuery = true)
    List<Long> suggest(@Param("me") Long me, @Param("limit") int limit);

    @Query("""
           select g.course.id as id, count(g) as total from StudyGroup g
           where g.course.id in :ids and g.status = :status group by g.course.id
           """)
    List<IdCount> countByCourseIds(@Param("ids") Collection<Long> ids, @Param("status") GroupStatus status);

    @Query("""
           select g from StudyGroup g
           where g.status in :statuses and lower(g.name) like :pattern escape '\\'
           order by g.id desc
           """)
    Page<StudyGroup> searchForAdmin(@Param("statuses") Collection<GroupStatus> statuses,
                                    @Param("pattern") String pattern, Pageable pageable);
}
