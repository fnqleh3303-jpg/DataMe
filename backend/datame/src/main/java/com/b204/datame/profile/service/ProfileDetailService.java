package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.AttachmentScoreEntity;
import com.b204.datame.profile.domain.ConversationStyleMetric;
import com.b204.datame.profile.domain.ConversationStyleTag;
import com.b204.datame.profile.domain.ProfileEntity;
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

    private final CurrentProfileFinder currentProfileFinder;
    private final AttachmentScoreRepository attachmentScoreRepository;

    public SpectrumResponseDto getSpectrum(Long userId, Long relationId) {
        ProfileEntity profile = currentProfileFinder.findByRelationId(userId, relationId);
        AttachmentScoreEntity attachment = attachmentScoreRepository
                .findByProfile_ProfileId(profile.getProfileId())
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_DETAIL_NOT_FOUND));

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

    private MetricResponse attachmentMetric(int stableRelationship, AttachmentScoreEntity attachment) {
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

        ConversationStyleTag dominant = avoidant == maximum
                ? ConversationStyleTag.AVOIDANT
                : anxious == maximum
                ? ConversationStyleTag.ANXIOUS
                : ConversationStyleTag.SECURE;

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
