package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.ProfileEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
