package vn.neu.edu.social.report.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.report.entity.Report;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {

    /** Lightweight projection loaded before lockTarget so Report is not cached in L1 before locking. */
    interface TargetRef {
        ReportTargetType getTargetType();
        Long getTargetId();
    }

    @Query("select r.targetType as targetType, r.targetId as targetId from Report r where r.id = :id")
    Optional<TargetRef> findTargetRefById(@Param("id") Long id);

    @Query(value = "SELECT pg_advisory_xact_lock(hashtext('report:' || :type || ':' || CAST(:targetId AS TEXT)))",
           nativeQuery = true)
    void lockTarget(@Param("type") String type, @Param("targetId") long targetId);

    boolean existsByReporterIdAndTargetTypeAndTargetIdAndStatus(
            Long reporterId, ReportTargetType targetType, Long targetId, ReportStatus status);

    List<Report> findByTargetTypeAndTargetIdAndStatus(
            ReportTargetType targetType, Long targetId, ReportStatus status);

    long countByTargetTypeAndTargetIdAndStatus(
            ReportTargetType targetType, Long targetId, ReportStatus status);

    @Query("""
           select r.targetId as id, count(r) as total from Report r
           where r.targetType = :type and r.targetId in :ids and r.status = :status
           group by r.targetId
           """)
    List<IdCount> countByTargets(@Param("type") ReportTargetType type,
                                 @Param("ids") Collection<Long> ids,
                                 @Param("status") ReportStatus status);

    @Query("""
           select r from Report r
           where r.status in :statuses and r.targetType in :types
           order by r.id desc
           """)
    Page<Report> search(@Param("statuses") Collection<ReportStatus> statuses,
                        @Param("types") Collection<ReportTargetType> types,
                        Pageable pageable);
}
