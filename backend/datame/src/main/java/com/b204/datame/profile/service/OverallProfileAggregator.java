package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.AttachmentScoreEntity;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.domain.WordAnalysisEntity;
import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.ProfileRepository;
import com.b204.datame.profile.repository.WordCountRepository;
import com.b204.datame.profile.share.domain.ProfileShareSettingEntity;
import com.b204.datame.profile.share.repository.ProfileShareSettingRepository;
import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.relation.repository.RelationTypeRepository;
import com.b204.datame.user.domain.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 종합(overall) 프로필 집계.
 *
 * <p>관계별 프로필이 저장된 직후에 같은 사용자의 종합 프로필을 새 행으로 쌓는다.
 * 관계 프로필과 마찬가지로 append-only이므로 이전 종합 프로필은 이력으로 남는다.</p>
 *
 * <p>집계 대상은 해당 사용자의 relation_type != 'overall' 인 모든 프로필이다.
 * 과거 이력을 모두 포함하며, 종합 프로필 자신은 반드시 제외한다.
 * 넣으면 업로드마다 자기 값이 다시 평균에 섞여 무한히 누적된다.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OverallProfileAggregator {

    private static final String OVERALL_RELATION_TYPE = "overall";

    // 종합 프로필만 기본 공개다.
    // ProfileCommandService.DEFAULT_PUBLIC(=false) 정책의 의도적 예외로,
    // 관계별 프로필은 그대로 비공개로 남고 '전체'만 처음부터 열려 있다.
    private static final boolean OVERALL_DEFAULT_PUBLIC = true;
    private static final int NEUTRAL_SCORE = 50;
    private final ProfileRepository profileRepository;
    private final WordCountRepository wordCountRepository;
    private final RelationTypeRepository relationTypeRepository;
    private final ProfileShareSettingRepository profileShareSettingRepository;
    private final StableRelationshipCalculator stableRelationshipCalculator;

    /**
     * 방금 저장한 관계 프로필까지 포함해 종합 프로필을 새로 만든다.
     *
     * <p>호출자 트랜잭션 안에서만 동작해야 한다. 별도 트랜잭션으로 돌면
     * 관계 프로필이 롤백된 뒤에도 종합 프로필만 남을 수 있다.</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Long aggregate(Long userId, Long latestProfileId) {
        List<ProfileEntity> targets =
                profileRepository.findAggregationTargets(userId, OVERALL_RELATION_TYPE);

        ProfileEntity latest = findLatest(targets, latestProfileId);

        ProfileEntity overall = buildOverall(targets, latest, findOverallRelation());
        mergeWords(overall, userId);

        Long overallProfileId = profileRepository.save(overall).getProfileId();
        ensureOverallShareSetting(latest.getUser(), overall.getRelation());

        log.info("종합 프로필 집계 완료. userId={}, overallProfileId={}, targetCount={}",
                userId, overallProfileId, targets.size());

        return overallProfileId;
    }

    // 자연어 필드를 복사할 기준이다.
    // created_at이 같은 행이 있을 수 있어 시간 대신 방금 만든 profileId로 찾는다.
    private ProfileEntity findLatest(List<ProfileEntity> targets, Long latestProfileId) {
        return targets.stream()
                .filter(profile -> profile.getProfileId().equals(latestProfileId))
                .findFirst()
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_NOT_FOUND));
    }

    private RelationEntity findOverallRelation() {
        return relationTypeRepository.findByRelationType(OVERALL_RELATION_TYPE)
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.INVALID_RELATION_ID));
    }

    private ProfileEntity buildOverall(
            List<ProfileEntity> targets,
            ProfileEntity latest,
            RelationEntity overallRelation
    ) {
        int avgAvoidant = average(targets, p -> p.getAttachmentScore().getAvoidantAttachment());
        int avgAnxious = average(targets, p -> p.getAttachmentScore().getAnxiousAttachment());
        int avgSecure = average(targets, p -> p.getAttachmentScore().getSecureAttachment());

        ProfileEntity overall = ProfileEntity.builder()
                .user(latest.getUser())
                .relation(overallRelation)
                // 자연어라 평균도 연결도 불가하다. 방금 만든 프로필 값을 그대로 쓴다.
                .conversationType(latest.getConversationType())
                .conversationTypeIntro(latest.getConversationTypeIntro())
                // 관계 안정성은 AI가 보내지 않는 파생 값이라
                // 평균이 아니라 평균 애착 점수로 다시 계산한다.
                .stableRelationship(
                        stableRelationshipCalculator.calculate(avgSecure, avgAnxious, avgAvoidant))
                .preferenceEnergy(averageNonNeutral(targets, ProfileEntity::getPreferenceEnergy))
                .reaction(averageNonNeutral(targets, ProfileEntity::getReaction))
                .replySpeed(averageNonNeutral(targets, ProfileEntity::getReplySpeed))
                .participationRate(averageNonNeutral(targets, ProfileEntity::getParticipationRate))
                .expression(averageNonNeutral(targets, ProfileEntity::getExpression))
                .isPublic(OVERALL_DEFAULT_PUBLIC)
                .build();

        overall.setAttachmentScore(AttachmentScoreEntity.builder()
                .profile(overall)
                .avoidantAttachment(avgAvoidant)
                .anxiousAttachment(avgAnxious)
                .secureAttachment(avgSecure)
                .build());

        WordAnalysisEntity latestWords = latest.getWordAnalysis();
        overall.setWordAnalysis(WordAnalysisEntity.builder()
                .profile(overall)
                .questionRate(average(targets, p -> p.getWordAnalysis().getQuestionRate()))
                // 비율이 아니라 하루 평균 횟수지만 상한만 없을 뿐이라 그대로 평균한다.
                .empathyDayAvg(average(targets, p -> p.getWordAnalysis().getEmpathyDayAvg()))
                .lmaoRate(average(targets, p -> p.getWordAnalysis().getLmaoRate()))
                .lolRate(average(targets, p -> p.getWordAnalysis().getLolRate()))
                // varchar(50) NOT NULL이라 conversationType과 같은 규칙을 쓴다.
                .observation(latestWords.getObservation())
                .aiAnalysis(latestWords.getAiAnalysis())
                .build());

        return overall;
    }

    // 나누어떨어지지 않을 때 버리면 실제보다 낮게 나오므로 반올림한다.
    // 대상이 1건이면 평균이 그 값 자체라 원본과 같은 종합 프로필이 만들어진다.
    private int average(List<ProfileEntity> targets, ToIntFunction<ProfileEntity> field) {
        double sum = targets.stream().mapToInt(field).sum();
        return (int) Math.round(sum / targets.size());
    }
    // 5축 평균이 정확히 50이면 대표 유형을 정할 수 없다.
    // AI 계약(NonNeutralScore)과 읽기 검증(validateBinaryScore)이 모두 50을 금지하므로
    // 파생 값인 종합 프로필도 같은 계약을 지켜야 한다.
    // 원본 값이 기울어진 쪽으로 1점 밀고, 반반이면 51로 둔다.
    private int averageNonNeutral(List<ProfileEntity> targets, ToIntFunction<ProfileEntity> field) {
        int value = average(targets, field);
        if (value != NEUTRAL_SCORE) {
            return value;
        }

        long above = targets.stream().mapToInt(field).filter(score -> score > NEUTRAL_SCORE).count();
        long below = targets.stream().mapToInt(field).filter(score -> score < NEUTRAL_SCORE).count();

        return above >= below ? NEUTRAL_SCORE + 1 : NEUTRAL_SCORE - 1;
    }

    // word_count는 (profile_id, word)가 UNIQUE다.
    // 관계별 단어를 그대로 옮기면 같은 단어끼리 충돌하므로 횟수를 합쳐 한 행으로 만든다.
    private void mergeWords(ProfileEntity overall, Long userId) {
        wordCountRepository.sumWordsByUser(userId, OVERALL_RELATION_TYPE).stream()
                .map(sum -> WordCountEntity.builder()
                        .profile(overall)
                        .word(sum.getWord())
                        .count(sum.getTotal().intValue())
                        .build())
                .forEach(overall::addWordCount);
    }

    /*
      실제 외부 공개 판정은 ProfileEntity.isPublic이 아니라 profile_share_setting이 한다.
      그래서 종합 프로필만 기본 공개로 두려면 이 행까지 만들어야 한다.

      단, 사용자가 '전체'를 비공개로 바꿔 뒀다면 재업로드가 그 선택을 되돌려서는 안 된다.
      그래서 없을 때만 만들고 기존 행은 건드리지 않는다.
    */
    private void ensureOverallShareSetting(UserEntity user, RelationEntity overallRelation) {
        boolean exists = profileShareSettingRepository
                .existsByUser_UserIdAndRelation_Id(user.getUserId(), overallRelation.getId());
        if (exists) {
            return;
        }

        profileShareSettingRepository.save(
                ProfileShareSettingEntity.create(user, overallRelation, OVERALL_DEFAULT_PUBLIC)
        );
    }
}
