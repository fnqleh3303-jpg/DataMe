package com.b204.datame.relation.init;

import com.b204.datame.relation.service.RelationTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 관계 코드 초기 적재. migration 도구(Flyway 등) 도입 시 이 클래스를 제거한다.
 */
@Component
@RequiredArgsConstructor
public class RelationDataInitializer implements ApplicationRunner {

    private final RelationTypeService relationTypeService;

    @Override
    public void run(ApplicationArguments args) {
        relationTypeService.initializeRelationTable();
    }
}
