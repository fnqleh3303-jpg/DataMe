package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CurrentProfileFinder {

    private static final String OVERALL_RELATION_TYPE = "overall";

    private final ProfileRepository profileRepository;

    public ProfileEntity findOverall(Long userId) {
        return profileRepository
                .findFirstByUser_UserIdAndRelation_RelationTypeOrderByCreatedAtDescProfileIdDesc(
                        userId,
                        OVERALL_RELATION_TYPE
                )
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_NOT_FOUND));
    }

    public ProfileEntity findByRelationId(Long userId, Long relationId) {
        if (!profileRepository.existsRelationId(relationId)) {
            throw new ProfileException(ProfileErrorCode.INVALID_RELATION_ID);
        }

        return profileRepository
                .findFirstByUser_UserIdAndRelation_IdOrderByCreatedAtDescProfileIdDesc(
                        userId,
                        relationId
                )
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_NOT_FOUND));
    }
}
