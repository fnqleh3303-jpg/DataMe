package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.ProfileEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    @Query("SELECT COUNT(relation) > 0 FROM RelationEntity relation WHERE relation.id = :relationId")
    boolean existsRelationId(@Param("relationId") Long relationId);

    @EntityGraph(attributePaths = "relation")
    Optional<ProfileEntity> findFirstByUser_UserIdAndRelation_RelationTypeOrderByCreatedAtDescProfileIdDesc(
            Long userId,
            String relationType
    );

    @EntityGraph(attributePaths = "relation")
    Optional<ProfileEntity> findFirstByUser_UserIdAndRelation_IdOrderByCreatedAtDescProfileIdDesc(
            Long userId,
            Long relationId
    );

    /** 전체 건수 조회가 필요 없는 프로필 이력 화면을 위해 Slice로 반환한다. */
    @EntityGraph(attributePaths = "relation")
    @Query("""
            SELECT profile
            FROM ProfileEntity profile
            WHERE profile.user.userId = :userId
            ORDER BY profile.createdAt DESC, profile.profileId DESC
            """)
    Slice<ProfileEntity> findHistoryByUserId(
            @Param("userId") Long userId,
            Pageable pageable
    );

    /** profileId와 사용자 ID를 함께 검사해 다른 사용자의 스냅샷 접근을 차단한다. */
    @EntityGraph(attributePaths = "relation")
    @Query("""
            SELECT profile
            FROM ProfileEntity profile
            WHERE profile.profileId = :snapshotProfileId
              AND profile.user.userId = :userId
            """)
    Optional<ProfileEntity> findSnapshotAnchor(
            @Param("userId") Long userId,
            @Param("snapshotProfileId") Long snapshotProfileId
    );

    /**
     * createdAt이 같을 때 기준점보다 나중에 생성된 profileId가 섞이지 않도록 복합 경계를 사용한다.
     * 호출부에서 크기가 1인 Pageable을 전달해 기준 시점의 최신 한 건만 가져온다.
     */
    @EntityGraph(attributePaths = "relation")
    @Query("""
            SELECT profile
            FROM ProfileEntity profile
            WHERE profile.user.userId = :userId
              AND profile.relation.id = :relationId
              AND (
                    profile.createdAt < :snapshotAt
                    OR (
                        profile.createdAt = :snapshotAt
                        AND profile.profileId <= :snapshotProfileId
                    )
              )
            ORDER BY profile.createdAt DESC, profile.profileId DESC
            """)
    List<ProfileEntity> findLatestByRelationAtSnapshot(
            @Param("userId") Long userId,
            @Param("relationId") Long relationId,
            @Param("snapshotAt") LocalDateTime snapshotAt,
            @Param("snapshotProfileId") Long snapshotProfileId,
            Pageable pageable
    );

    /** 관계별 과거 비교에 사용할 동일 시점의 종합 프로필을 찾는다. */
    @EntityGraph(attributePaths = "relation")
    @Query("""
            SELECT profile
            FROM ProfileEntity profile
            WHERE profile.user.userId = :userId
              AND profile.relation.relationType = :relationType
              AND (
                    profile.createdAt < :snapshotAt
                    OR (
                        profile.createdAt = :snapshotAt
                        AND profile.profileId <= :snapshotProfileId
                    )
              )
            ORDER BY profile.createdAt DESC, profile.profileId DESC
            """)
    List<ProfileEntity> findLatestByRelationTypeAtSnapshot(
            @Param("userId") Long userId,
            @Param("relationType") String relationType,
            @Param("snapshotAt") LocalDateTime snapshotAt,
            @Param("snapshotProfileId") Long snapshotProfileId,
            Pageable pageable
    );

    /**
     * 공유 설정 화면의 hasProfile 계산에 필요한 관계 ID만 한 번에 조회한다.
     * 프로필 이력은 여러 행일 수 있으므로 DISTINCT로 관계 중복을 제거한다.
     */
    @Query("""
            SELECT DISTINCT profile.relation.id
            FROM ProfileEntity profile
            WHERE profile.user.userId = :userId
            """)
    List<Long> findDistinctRelationIdsByUserId(@Param("userId") Long userId);

    /**
     * 종합 프로필 집계 대상. 과거 이력을 모두 포함한다.
     * 종합 프로필 자신을 넣으면 값이 계속 누적되므로 반드시 제외한다.
     *
     * <p>애착 점수와 말습관은 프로필과 한 트랜잭션으로 저장되므로 항상 존재한다.
     * 매 프로필마다 다시 조회하지 않도록 JOIN FETCH로 한 번에 가져온다.</p>
     */
    @Query("""
            SELECT profile
            FROM ProfileEntity profile
            JOIN FETCH profile.attachmentScore
            JOIN FETCH profile.wordAnalysis
            WHERE profile.user.userId = :userId
              AND profile.relation.relationType <> :overallRelationType
            """)
    List<ProfileEntity> findAggregationTargets(
            @Param("userId") Long userId,
            @Param("overallRelationType") String overallRelationType
    );
}
