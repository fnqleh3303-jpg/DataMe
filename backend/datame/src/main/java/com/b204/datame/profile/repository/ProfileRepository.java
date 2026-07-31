package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.ProfileEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
