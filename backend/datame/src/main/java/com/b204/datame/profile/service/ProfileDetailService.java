package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.AttachmentScoreEntity;
import com.b204.datame.profile.domain.ConversationStyleMetric;
import com.b204.datame.profile.domain.ConversationStyleTag;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.dto.res.RelationTraitComparisonResponseDto;
import com.b204.datame.profile.dto.res.RelationTraitComparisonResponseDto.ComparisonLevel;
import com.b204.datame.profile.dto.res.RelationTraitComparisonResponseDto.MetricComparisonResponse;
import com.b204.datame.profile.dto.res.SpectrumResponseDto;
import com.b204.datame.profile.dto.res.SpectrumResponseDto.MetricResponse;
import com.b204.datame.profile.dto.res.SpectrumResponseDto.TagResponse;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.AttachmentScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileDetailService {

    private static final String OVERALL_RELATION_TYPE = "overall";

    private final CurrentProfileFinder currentProfileFinder;
    private final AttachmentScoreRepository attachmentScoreRepository;

    public SpectrumResponseDto getSpectrum(Long userId, Long relationId) {
        return toSpectrum(currentProfileFinder.findByRelationId(userId, relationId));
    }

    /** 현재 프로필과 과거 프로필이 같은 스펙트럼 변환 규칙을 사용하도록 엔티티 변환을 분리한다. */
    public SpectrumResponseDto toSpectrum(ProfileEntity profile) {
        AttachmentScoreEntity attachment = findAttachment(profile);

        validateText(profile.getConversationType());
        validateText(profile.getConversationTypeIntro());
        validateRange(profile.getStableRelationship());

        return new SpectrumResponseDto(
                profile.getProfileId(),
                profile.getRelation().getId(),
                profile.getRelation().getRelationType(),
                profile.getConversationType(),
                profile.getConversationTypeIntro(),
                List.of(
                        attachmentMetric(profile.getStableRelationship(), attachment),
                        binaryMetric(
                                ConversationStyleMetric.PREFERENCE_ENERGY,
                                profile.getPreferenceEnergy(),
                                ConversationStyleTag.PRINCESS,
                                ConversationStyleTag.GENERAL
                        ),
                        binaryMetric(
                                ConversationStyleMetric.REACTION,
                                profile.getReaction(),
                                ConversationStyleTag.ANGEL,
                                ConversationStyleTag.DEVIL
                        ),
                        binaryMetric(
                                ConversationStyleMetric.REPLY_SPEED,
                                profile.getReplySpeed(),
                                ConversationStyleTag.RABBIT,
                                ConversationStyleTag.TURTLE
                        ),
                        binaryMetric(
                                ConversationStyleMetric.PARTICIPATION_RATE,
                                profile.getParticipationRate(),
                                ConversationStyleTag.FACILITATOR,
                                ConversationStyleTag.AUDIENCE
                        ),
                        binaryMetric(
                                ConversationStyleMetric.EXPRESSION,
                                profile.getExpression(),
                                ConversationStyleTag.EXPRESSIVE,
                                ConversationStyleTag.RESERVED
                        )
                )
        );
    }

    public RelationTraitComparisonResponseDto getRelationComparison(Long userId, Long relationId) {
        ProfileEntity relationProfile = currentProfileFinder.findByRelationId(userId, relationId);
        validateRelationComparisonTarget(relationProfile);
        ProfileEntity overallProfile = currentProfileFinder.findOverall(userId);
        return toRelationComparison(overallProfile, relationProfile);
    }

    public RelationTraitComparisonResponseDto toRelationComparison(
            ProfileEntity overallProfile,
            ProfileEntity relationProfile
    ) {
        validateRelationComparisonTarget(relationProfile);
        String relationType = relationProfile.getRelation().getRelationType();

        validateText(relationProfile.getConversationType());
        validateText(relationProfile.getConversationTypeIntro());

        // AI는 애착 최고점을 하나만 제공하며, 동률은 데이터 계약 위반으로 방어합니다.
        AttachmentScoreEntity relationAttachment = findAttachment(relationProfile);
        String representativeAttachment = resolveDominantAttachmentTag(relationAttachment).getLabel();

        // 화면의 스펙트럼과 동일한 고정 순서로 내려 프런트의 별도 정렬을 방지합니다.
        List<MetricComparisonResponse> metrics = List.of(
                compareMetric(
                        ConversationStyleMetric.STABLE_RELATIONSHIP,
                        overallProfile.getStableRelationship(),
                        relationProfile.getStableRelationship(),
                        relationType,
                        representativeAttachment
                ),
                compareMetric(
                        ConversationStyleMetric.PREFERENCE_ENERGY,
                        overallProfile.getPreferenceEnergy(),
                        relationProfile.getPreferenceEnergy(),
                        relationType,
                        null
                ),
                compareMetric(
                        ConversationStyleMetric.REACTION,
                        overallProfile.getReaction(),
                        relationProfile.getReaction(),
                        relationType,
                        null
                ),
                compareMetric(
                        ConversationStyleMetric.REPLY_SPEED,
                        overallProfile.getReplySpeed(),
                        relationProfile.getReplySpeed(),
                        relationType,
                        null
                ),
                compareMetric(
                        ConversationStyleMetric.PARTICIPATION_RATE,
                        overallProfile.getParticipationRate(),
                        relationProfile.getParticipationRate(),
                        relationType,
                        null
                ),
                compareMetric(
                        ConversationStyleMetric.EXPRESSION,
                        overallProfile.getExpression(),
                        relationProfile.getExpression(),
                        relationType,
                        null
                )
        );

        return new RelationTraitComparisonResponseDto(
                overallProfile.getProfileId(),
                relationProfile.getProfileId(),
                relationProfile.getRelation().getId(),
                relationType,
                relationProfile.getConversationType(),
                relationProfile.getConversationTypeIntro(),
                metrics
        );
    }

    private void validateRelationComparisonTarget(ProfileEntity relationProfile) {
        if (OVERALL_RELATION_TYPE.equals(relationProfile.getRelation().getRelationType())) {
            throw new ProfileException(ProfileErrorCode.INVALID_RELATION_ID);
        }
    }

    private AttachmentScoreEntity findAttachment(ProfileEntity profile) {
        return attachmentScoreRepository
                .findByProfile_ProfileId(profile.getProfileId())
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_DETAIL_NOT_FOUND));
    }

    private MetricComparisonResponse compareMetric(
            ConversationStyleMetric metric,
            int overallScore,
            int relationScore,
            String relationType,
            String representativeTag
    ) {
        if (metric == ConversationStyleMetric.STABLE_RELATIONSHIP) {
            validateRange(overallScore);
            validateRange(relationScore);
        } else {
            // 5개 이진 축의 원점수는 primary 유형 비율이며 50점은 기존 계약상 허용하지 않습니다.
            validateBinaryScore(overallScore);
            validateBinaryScore(relationScore);
        }

        int difference = relationScore - overallScore;
        ComparisonLevel level = RelationComparisonInsightGenerator.classify(difference);

        return new MetricComparisonResponse(
                metric.name(),
                metric.getLabel(),
                overallScore,
                relationScore,
                difference,
                level,
                representativeTag,
                RelationComparisonInsightGenerator.generate(
                        metric,
                        relationType,
                        level,
                        representativeTag
                )
        );
    }

    private MetricResponse attachmentMetric(int stableRelationship, AttachmentScoreEntity attachment) {
        int avoidant = attachment.getAvoidantAttachment();
        int anxious = attachment.getAnxiousAttachment();
        int secure = attachment.getSecureAttachment();

        ConversationStyleTag dominant = resolveDominantAttachmentTag(attachment);

        return new MetricResponse(
                ConversationStyleMetric.STABLE_RELATIONSHIP.name(),
                ConversationStyleMetric.STABLE_RELATIONSHIP.getLabel(),
                stableRelationship,
                ConversationStyleMetric.STABLE_RELATIONSHIP.getSelectionRule().name(),
                dominant.getLabel(),
                List.of(
                        tag(ConversationStyleTag.AVOIDANT, avoidant, dominant),
                        tag(ConversationStyleTag.ANXIOUS, anxious, dominant),
                        tag(ConversationStyleTag.SECURE, secure, dominant)
                )
        );
    }

    /**
     * 스펙트럼 조회와 관계 비교가 같은 애착 최고점 판정 규칙을 공유하도록 분리합니다.
     */
    private ConversationStyleTag resolveDominantAttachmentTag(AttachmentScoreEntity attachment) {
        int avoidant = attachment.getAvoidantAttachment();
        int anxious = attachment.getAnxiousAttachment();
        int secure = attachment.getSecureAttachment();

        validateRange(avoidant);
        validateRange(anxious);
        validateRange(secure);

        int maximum = Math.max(avoidant, Math.max(anxious, secure));
        int maximumCount = (avoidant == maximum ? 1 : 0)
                + (anxious == maximum ? 1 : 0)
                + (secure == maximum ? 1 : 0);
        if (maximumCount != 1) {
            throw invalidDetail();
        }

        return avoidant == maximum
                ? ConversationStyleTag.AVOIDANT
                : anxious == maximum
                ? ConversationStyleTag.ANXIOUS
                : ConversationStyleTag.SECURE;
    }

    private MetricResponse binaryMetric(
            ConversationStyleMetric metric,
            int primaryScore,
            ConversationStyleTag primaryTag,
            ConversationStyleTag oppositeTag
    ) {
        validateBinaryScore(primaryScore);

        int oppositeScore = 100 - primaryScore;
        ConversationStyleTag dominant = primaryScore > 50 ? primaryTag : oppositeTag;

        return new MetricResponse(
                metric.name(),
                metric.getLabel(),
                primaryScore,
                metric.getSelectionRule().name(),
                dominant.getLabel(),
                List.of(
                        tag(primaryTag, primaryScore, dominant),
                        tag(oppositeTag, oppositeScore, dominant)
                )
        );
    }

    private TagResponse tag(ConversationStyleTag tag, int score, ConversationStyleTag dominant) {
        return new TagResponse(
                tag.name(),
                tag.getLabel(),
                score,
                tag == dominant,
                tag.getDescription()
        );
    }

    private void validateBinaryScore(int score) {
        validateRange(score);
        if (score == 50) {
            throw invalidDetail();
        }
    }

    private void validateRange(int score) {
        if (score < 0 || score > 100) {
            throw invalidDetail();
        }
    }

    private void validateText(String value) {
        if (value == null || value.isBlank()) {
            throw invalidDetail();
        }
    }

    private ProfileException invalidDetail() {
        return new ProfileException(ProfileErrorCode.INVALID_PROFILE_DETAIL);
    }
}
