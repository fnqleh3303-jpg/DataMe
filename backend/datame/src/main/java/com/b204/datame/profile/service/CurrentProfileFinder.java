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

    private final ProfileRepository profileRepository;

    public ProfileEntity find(Long userId, String relationType) {
        if (!profileRepository.existsRelationType(relationType)) {
            throw new ProfileException(ProfileErrorCode.INVALID_RELATION_TYPE);
        }

        return profileRepository
                .findFirstByUser_UserIdAndRelation_RelationTypeOrderByCreatedAtDescProfileIdDesc(
                        userId,
                        relationType
                )
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_NOT_FOUND));
    }
}
