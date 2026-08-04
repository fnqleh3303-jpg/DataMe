package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 프로필 업데이트 한 건을 기준점으로 삼아, 그 시점에 유효했던 관계별 프로필을 찾는다.
 * 날짜만으로는 같은 시각의 여러 업데이트 순서를 구분할 수 없어 profileId를 함께 사용한다.
 */
@Component
@RequiredArgsConstructor
public class HistoricalProfileFinder {

    private static final String OVERALL_RELATION_TYPE = "overall";
    private static final PageRequest FIRST_RESULT = PageRequest.of(0, 1);

    private final ProfileRepository profileRepository;

    /** 다른 사용자의 profileId는 존재 여부를 노출하지 않고 PROFILE_NOT_FOUND로 처리한다. */
    public ProfileEntity findAnchor(Long userId, Long snapshotProfileId) {
        return profileRepository.findSnapshotAnchor(userId, snapshotProfileId)
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_NOT_FOUND));
    }

    /** 기준 시점보다 먼저 생성된 요청 관계 프로필 중 가장 최신 한 건을 반환한다. */
    public ProfileEntity findByRelationAt(Long userId, Long relationId, ProfileEntity anchor) {
        if (!profileRepository.existsRelationId(relationId)) {
            throw new ProfileException(ProfileErrorCode.INVALID_RELATION_ID);
        }

        return firstOrNotFound(profileRepository.findLatestByRelationAtSnapshot(
                userId,
                relationId,
                anchor.getCreatedAt(),
                anchor.getProfileId(),
                FIRST_RESULT
        ));
    }

    /** 관계별 비교에 사용할 종합 프로필도 반드시 같은 기준 시점으로 조회한다. */
    public ProfileEntity findOverallAt(Long userId, ProfileEntity anchor) {
        return firstOrNotFound(profileRepository.findLatestByRelationTypeAtSnapshot(
                userId,
                OVERALL_RELATION_TYPE,
                anchor.getCreatedAt(),
                anchor.getProfileId(),
                FIRST_RESULT
        ));
    }

    private ProfileEntity firstOrNotFound(List<ProfileEntity> profiles) {
        return profiles.stream()
                .findFirst()
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_NOT_FOUND));
    }
}
