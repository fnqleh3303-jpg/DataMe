package com.b204.datame.relation.repository;

import com.b204.datame.relation.domain.RelationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RelationTypeRepository extends JpaRepository<RelationEntity, Long>{
    List<RelationEntity> findAllByOrderByIdAsc();

}