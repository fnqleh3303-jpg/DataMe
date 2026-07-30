package com.b204.datame.relation.service;

import com.b204.datame.relation.dto.res.RelationTypeResponDto;
import com.b204.datame.relation.repository.RelationTypeRepository;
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
}