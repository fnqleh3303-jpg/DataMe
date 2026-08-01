package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.WordAnalysisEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WordAnalysisRepository extends JpaRepository<WordAnalysisEntity, Long> {

    Optional<WordAnalysisEntity> findByProfile_ProfileId(Long profileId);
}
