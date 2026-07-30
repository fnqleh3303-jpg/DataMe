package com.b204.datame.relation.dto.res;

import com.b204.datame.relation.domain.RelationEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RelationTypeResponDto {

    private Long relationId;
    private String relationType;

    public static RelationTypeResponDto from(RelationEntity entity){
        return new RelationTypeResponDto(
                entity.getId(), entity.getRelationType()
        );
    }

}



