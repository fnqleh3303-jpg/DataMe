package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.dto.res.ProfileHistoryDetailResponseDto;
import com.b204.datame.profile.dto.res.ProfileHistorySliceResponseDto;
import com.b204.datame.profile.dto.res.ProfileHistorySliceResponseDto.HistoryItem;
import com.b204.datame.profile.dto.res.ProfileResponseDto;
import com.b204.datame.profile.dto.res.RelationTraitComparisonResponseDto;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileHistoryQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String OVERALL_RELATION_TYPE = "overall";

    private final ProfileRepository profileRepository;
    private final HistoricalProfileFinder historicalProfileFinder;
    private final ProfileDetailService profileDetailService;
    private final WordHabitQueryService wordHabitQueryService;

    /** Spring Slice는 다음 페이지 존재 여부만 조회하므로 전체 건수 count 쿼리를 실행하지 않는다. */
    public ProfileHistorySliceResponseDto getHistory(Long userId, int page, int size) {
        validatePagination(page, size);

        Slice<ProfileEntity> profiles = profileRepository.findHistoryByUserId(
                userId,
                PageRequest.of(page, size)
        );

        return new ProfileHistorySliceResponseDto(
                profiles.getContent().stream()
                        .map(this::toHistoryItem)
                        .toList(),
                profiles.getNumber(),
                profiles.getSize(),
                profiles.hasNext()
        );
    }

    /**
     * snapshotProfileId는 화면에 표시할 프로필 자체가 아니라 전체 프로필 상태의 시간 기준점이다.
     * 따라서 반환되는 profile.profileId와 snapshotProfileId는 서로 다를 수 있다.
     */
    public ProfileHistoryDetailResponseDto getHistoryDetail(
            Long userId,
            Long snapshotProfileId,
            Long relationId
    ) {
        ProfileEntity anchor = historicalProfileFinder.findAnchor(userId, snapshotProfileId);
        ProfileEntity profile = historicalProfileFinder.findByRelationAt(userId, relationId, anchor);

        RelationTraitComparisonResponseDto comparison = null;
        if (!OVERALL_RELATION_TYPE.equals(profile.getRelation().getRelationType())) {
            // 현재 종합 프로필을 섞지 않고 선택한 스냅샷 시점의 종합 프로필과 비교한다.
            ProfileEntity overallProfile = historicalProfileFinder.findOverallAt(userId, anchor);
            comparison = profileDetailService.toRelationComparison(overallProfile, profile);
        }

        return new ProfileHistoryDetailResponseDto(
                anchor.getProfileId(),
                anchor.getCreatedAt(),
                relationId,
                toProfileResponse(profile),
                profileDetailService.toSpectrum(profile),
                wordHabitQueryService.toWordHabits(profile),
                comparison
        );
    }

    private HistoryItem toHistoryItem(ProfileEntity profile) {
        return new HistoryItem(
                profile.getProfileId(),
                profile.getCreatedAt(),
                profile.getRelation().getId(),
                profile.getRelation().getRelationType(),
                profile.getConversationType()
        );
    }

    private ProfileResponseDto toProfileResponse(ProfileEntity profile) {
        return new ProfileResponseDto(
                profile.getProfileId(),
                profile.getRelation().getId(),
                profile.getRelation().getRelationType(),
                profile.getConversationType(),
                profile.getConversationTypeIntro(),
                profile.getCreatedAt()
        );
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ProfileException(ProfileErrorCode.INVALID_PAGINATION);
        }
    }
}
