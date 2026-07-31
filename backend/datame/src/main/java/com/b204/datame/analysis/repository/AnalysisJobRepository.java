package com.b204.datame.analysis.repository;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.domain.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AnalysisJobRepository extends JpaRepository<AnalysisJobEntity, Long> {

    // 키 발급 시 재사용할 미사용 작업 조회. 여러 건이면 가장 최근 것을 쓴다.
    Optional<AnalysisJobEntity> findFirstByUserIdAndStatusOrderByIdDesc(Long userId, JobStatus status);

    // 소유권까지 한 번에 검증한다. 남의 작업이면 조회 결과가 없어 404로 처리된다.
    Optional<AnalysisJobEntity> findByIdAndUserId(Long id, Long userId);
}
