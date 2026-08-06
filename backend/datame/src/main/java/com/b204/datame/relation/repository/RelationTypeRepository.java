package com.b204.datame.relation.repository;

import com.b204.datame.relation.domain.RelationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RelationTypeRepository extends JpaRepository<RelationEntity, Long>{
    List<RelationEntity> findAllByOrderByIdAsc();

    // 시딩 순서에 따라 정해지는 relation_id를 코드에 박지 않기 위해 타입으로 찾는다.
    Optional<RelationEntity> findByRelationType(String relationType);

}