package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.AttachmentScoreEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AttachmentScoreRepository extends JpaRepository<AttachmentScoreEntity, Long> {

    Optional<AttachmentScoreEntity> findByProfile_ProfileId(Long profileId);
}
