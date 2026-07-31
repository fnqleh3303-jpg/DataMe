package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.dto.res.ProfileResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileQueryService {

    private final CurrentProfileFinder currentProfileFinder;

    public ProfileResponseDto getOverallProfile(Long userId) {
        return toResponse(currentProfileFinder.findOverall(userId));
    }

    public ProfileResponseDto getRelationProfile(Long userId, Long relationId) {
        return toResponse(currentProfileFinder.findByRelationId(userId, relationId));
    }

    private ProfileResponseDto toResponse(ProfileEntity profile) {
        return new ProfileResponseDto(
                profile.getProfileId(),
                profile.getRelation().getId(),
                profile.getRelation().getRelationType(),
                profile.getConversationType(),
                profile.getConversationTypeIntro(),
                profile.getCreatedAt()
        );
    }
}
