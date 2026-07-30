package com.b204.datame.relation.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame.relation.dto.res.RelationTypeResponDto;
import com.b204.datame.relation.service.RelationTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/relation")
@RequiredArgsConstructor
public class RelationController {

    private final RelationTypeService relationTypeService;

    // 관계 코드 조회
    @GetMapping
    public ResponseEntity<ApiResponse<List<RelationTypeResponDto>>> getRelations() {
        List<RelationTypeResponDto> res = relationTypeService.findAll();
        return ResponseEntity.ok(ApiResponse.success(res));
    }
}