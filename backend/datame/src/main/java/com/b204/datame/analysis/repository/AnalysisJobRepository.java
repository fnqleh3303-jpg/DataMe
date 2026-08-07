package com.b204.datame.analysis.repository;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.domain.JobStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AnalysisJobRepository extends JpaRepository<AnalysisJobEntity, Long> {

    // 키 발급 시 재사용할 미사용 작업 조회. 여러 건이면 가장 최근 것을 쓴다.
    Optional<AnalysisJobEntity> findFirstByUserUserIdAndStatusOrderByIdDesc(Long userId, JobStatus status);

    // 소유권까지 한 번에 검증한다. 남의 작업이면 조회 결과가 없어 404로 처리된다.
    Optional<AnalysisJobEntity> findByIdAndUserUserId(Long id, Long userId);

    // 타임아웃 배치가 멈춘 작업을 찾는다.
    // created_at이 아니라 updated_at 기준이라 진행 중인 작업은 걸리지 않는다.
    List<AnalysisJobEntity> findAllByStatusInAndUpdatedAtBefore(
            Collection<JobStatus> statuses,
            LocalDateTime threshold
    );

    @Query("""
            SELECT job.id
            FROM AnalysisJobEntity job
            WHERE (job.status = :completedStatus AND job.updatedAt < :completedCutoff)
               OR (job.status = :failedStatus AND job.updatedAt < :failedCutoff)
            ORDER BY job.updatedAt ASC, job.id ASC
            """)
    List<Long> findCleanupTargetIds(
            @Param("completedStatus") JobStatus completedStatus,
            @Param("completedCutoff") LocalDateTime completedCutoff,
            @Param("failedStatus") JobStatus failedStatus,
            @Param("failedCutoff") LocalDateTime failedCutoff,
            Pageable pageable
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM AnalysisJobEntity job
            WHERE job.id IN :ids
              AND ((job.status = :completedStatus AND job.updatedAt < :completedCutoff)
                OR (job.status = :failedStatus AND job.updatedAt < :failedCutoff))
            """)
    int deleteCleanupTargets(
            @Param("ids") Collection<Long> ids,
            @Param("completedStatus") JobStatus completedStatus,
            @Param("completedCutoff") LocalDateTime completedCutoff,
            @Param("failedStatus") JobStatus failedStatus,
            @Param("failedCutoff") LocalDateTime failedCutoff
    );
}
