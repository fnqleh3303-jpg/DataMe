package com.b204.datame.profile.share.service;

import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.dto.res.SpectrumResponseDto;
import com.b204.datame.profile.dto.res.SpectrumResponseDto.MetricResponse;
import com.b204.datame.profile.dto.res.SpectrumResponseDto.TagResponse;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.ProfileRepository;
import com.b204.datame.profile.repository.WordCountRepository;
import com.b204.datame.profile.service.ProfileDetailService;
import com.b204.datame.profile.share.domain.ProfileShareSettingEntity;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse.DominantTagResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse.OwnerResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse.ProfileResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse.SpectrumMetricResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse.VisibleRelationResponse;
import com.b204.datame.profile.share.dto.res.PublicProfileResponse.WordCountResponse;
import com.b204.datame.profile.share.exception.ProfileShareErrorCode;
import com.b204.datame.profile.share.exception.ProfileShareException;
import com.b204.datame.profile.share.repository.ProfileShareSettingRepository;
import com.b204.datame.relation.repository.RelationTypeRepository;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserImageEntity;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicProfileQueryService {

    private static final String OVERALL_RELATION_TYPE = "overall";

    private final UserRepository userRepository;
    private final RelationTypeRepository relationTypeRepository;
    private final ProfileShareSettingRepository profileShareSettingRepository;
    private final ProfileRepository profileRepository;
    private final ProfileDetailService profileDetailService;
    private final WordCountRepository wordCountRepository;

    /** 공개 설정과 실제 분석 프로필이 모두 존재하는 관계만 방문자 응답으로 조립한다. */
    public PublicProfileResponse getPublicProfile(Long userId, Long requestedRelationId) {
        UserEntity owner = findOwner(userId);
        validateRequestedRelation(requestedRelationId);
        List<ProfileShareSettingEntity> visibleSettings = findVisibleSettings(userId);
        ProfileShareSettingEntity selectedSetting = selectSetting(
                visibleSettings,
                requestedRelationId
        );

        Long selectedRelationId = selectedSetting.getRelation().getId();
        SpectrumResponseDto spectrum = profileDetailService.getSpectrum(userId, selectedRelationId);
        List<WordCountResponse> wordCounts = wordCountRepository
                .findTop10ByProfile_ProfileIdOrderByCountDescWordAsc(spectrum.profileId())
                .stream()
                .map(this::toWordCount)
                .toList();

        List<VisibleRelationResponse> visibleRelations = visibleSettings.stream()
                .map(this::toVisibleRelation)
                .toList();

        return new PublicProfileResponse(
                toOwner(owner),
                visibleRelations,
                toVisibleRelation(selectedSetting),
                new ProfileResponse(
                        spectrum.conversationType(),
                        spectrum.conversationTypeIntro(),
                        spectrum.metrics().stream().map(this::toSpectrumMetric).toList(),
                        wordCounts
                )
        );
    }

    private UserEntity findOwner(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ProfileShareException(
                        ProfileShareErrorCode.SHARED_PROFILE_NOT_FOUND
                ));
    }

    private List<ProfileShareSettingEntity> findVisibleSettings(Long userId) {
        Set<Long> profileRelationIds = new HashSet<>(
                profileRepository.findDistinctRelationIdsByUserId(userId)
        );

        List<ProfileShareSettingEntity> visibleSettings = profileShareSettingRepository
                .findAllByUser_UserIdAndIsPublicTrueOrderByRelation_IdAsc(userId)
                .stream()
                // 공개 설정이 남아 있어도 실제 프로필이 사라졌다면 방문자에게 관계를 노출하지 않는다.
                .filter(setting -> profileRelationIds.contains(setting.getRelation().getId()))
                .toList();

        if (visibleSettings.isEmpty()) {
            throw new ProfileShareException(ProfileShareErrorCode.PROFILE_PRIVATE);
        }
        return visibleSettings;
    }

    private void validateRequestedRelation(Long requestedRelationId) {
        if (requestedRelationId != null && !relationTypeRepository.existsById(requestedRelationId)) {
            throw new ProfileShareException(ProfileShareErrorCode.INVALID_RELATION_ID);
        }
    }

    private ProfileShareSettingEntity selectSetting(
            List<ProfileShareSettingEntity> visibleSettings,
            Long requestedRelationId
    ) {
        if (requestedRelationId != null) {
            return visibleSettings.stream()
                    .filter(setting -> setting.getRelation().getId().equals(requestedRelationId))
                    .findFirst()
                    .orElseThrow(() -> new ProfileShareException(
                            ProfileShareErrorCode.PROFILE_PRIVATE
                    ));
        }

        return visibleSettings.stream()
                .filter(setting -> OVERALL_RELATION_TYPE.equals(
                        setting.getRelation().getRelationType()
                ))
                .findFirst()
                // Repository가 관계 ID 순서를 보장하므로 overall이 없으면 첫 공개 관계를 선택한다.
                .orElse(visibleSettings.getFirst());
    }

    private OwnerResponse toOwner(UserEntity owner) {
        UserImageEntity image = owner.getUserImageEntity();
        return new OwnerResponse(
                owner.getName(),
                owner.getNickname(),
                image == null ? null : image.getImagePath()
        );
    }

    private VisibleRelationResponse toVisibleRelation(ProfileShareSettingEntity setting) {
        return new VisibleRelationResponse(
                setting.getRelation().getId(),
                setting.getRelation().getRelationType()
        );
    }

    private SpectrumMetricResponse toSpectrumMetric(MetricResponse metric) {
        List<TagResponse> dominantTags = metric.tags().stream()
                .filter(TagResponse::isDominant)
                .toList();
        if (dominantTags.size() != 1) {
            throw new ProfileException(ProfileErrorCode.INVALID_PROFILE_DETAIL);
        }

        TagResponse dominantTag = dominantTags.getFirst();
        return new SpectrumMetricResponse(
                metric.code(),
                metric.label(),
                metric.score(),
                new DominantTagResponse(
                        dominantTag.code(),
                        dominantTag.label(),
                        dominantTag.description()
                )
        );
    }

    private WordCountResponse toWordCount(WordCountEntity wordCount) {
        return new WordCountResponse(wordCount.getWord(), wordCount.getCount());
    }
}
