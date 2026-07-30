package com.b204.datame.relation.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Entity
@Table(name = "relation_type")
@Getter
@RequiredArgsConstructor
public class RelationEntity {
    public RelationEntity(String relationType) {
        this.relationType = relationType;
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "relation_id")
    private Long id;

    @Column(name = "relation_type", nullable = false, length = 10, unique = true)
    private String relationType;


}
