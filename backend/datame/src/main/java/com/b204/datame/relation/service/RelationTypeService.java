package com.b204.datame.relation.service;

import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.relation.dto.res.RelationTypeResponDto;
import com.b204.datame.relation.repository.RelationTypeRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RelationTypeService {

    private final RelationTypeRepository relationTypeRepository;

    // 관계 코드 조회
    public List<RelationTypeResponDto> findAll() {
            return relationTypeRepository.findAllByOrderByIdAsc()
                .stream()
                .map(RelationTypeResponDto::from)
                .toList();
    }

    // 관계 코드 초기 적재. migration 도구 도입 시 제거
    @Transactional
    public void initializeRelationTable() {
        if (relationTypeRepository.count() > 0) {
            return;
        }

        RelationEntity entity = new RelationEntity("overall");
        relationTypeRepository.save(entity);
        entity = new RelationEntity("friend");
        relationTypeRepository.save(entity);
        entity = new RelationEntity("romantic");
        relationTypeRepository.save(entity);
        entity = new RelationEntity("family");
        relationTypeRepository.save(entity);
        entity = new RelationEntity("colleague");
        relationTypeRepository.save(entity);
        entity = new RelationEntity("other");
        relationTypeRepository.save(entity);


    }
}

