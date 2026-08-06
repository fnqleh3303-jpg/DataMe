package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.AttachmentScoreEntity;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.domain.WordAnalysisEntity;
import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.dto.req.ProfileCreateCommand;
import com.b204.datame.profile.repository.ProfileRepository;
import com.b204.datame.profile_update_log.domain.ProfileUpdateLogEntity;
import com.b204.datame.profile_update_log.repository.ProfileUpdateLogRepository;
import com.b204.datame.relation.repository.RelationTypeRepository;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProfileCommandService {

    // 신규 프로필은 비공개로 만든다. 공개 전환은 사용자가 직접 한다.
    private static final boolean DEFAULT_PUBLIC = false;

    private final ProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final RelationTypeRepository relationTypeRepository;
    private final StableRelationshipCalculator stableRelationshipCalculator;
    private final ProfileUpdateLogRepository profileUpdateLogRepository;
    // 분석 결과로 프로필과 딸린 세 테이블을 저장한다.
    // 한 트랜잭션으로 묶어야 애착 점수 없는 프로필 같은 반쪽 상태가 남지 않는다.
    @Transactional
    public Long create(ProfileCreateCommand command) {
        ProfileEntity profile = toProfile(command);

        profile.setAttachmentScore(toAttachmentScore(profile, command.attachment()));
        profile.setWordAnalysis(toWordAnalysis(profile, command.wordHabit()));
        addWords(profile, command.words());

        ProfileUpdateLogEntity logEntity = ProfileUpdateLogEntity.builder()
                .user(profile.getUser())
                .relation(profile.getRelation())

                .build();
        profileRepository.findFirstByUser_UserIdAndRelation_IdOrderByCreatedAtDescProfileIdDesc(profile.getUser().getUserId(), command.relationId())
                .ifPresentOrElse((profileEntity) -> {
                    logEntity.setLog(String.format("%s 님이 (%s) 관계가 갱신됐어요.", profile.getUser().getName(),
                            profile.getRelation().getRelationType()));
                }, () -> {
                    logEntity.setLog(String.format("%s 님이 새 관계(%s)를 채웠어요.", profile.getUser().getName(),
                            profile.getRelation().getRelationType()));
                });
        profileUpdateLogRepository.save(logEntity);
        return profileRepository.save(profile).getProfileId();
    }

    // 이전 프로필은 그대로 둔다. 새 행이 곧 현재 프로필이다.
    private ProfileEntity toProfile(ProfileCreateCommand command) {
        ProfileCreateCommand.Spectrum spectrum = command.spectrum();
        ProfileCreateCommand.Attachment attachment = command.attachment();

        return ProfileEntity.builder()
                // 호출 전에 analysis_job 행으로 존재를 검증했으므로 프록시만 붙인다.
                .user(userRepository.getReferenceById(command.userId()))
                .relation(relationTypeRepository.getReferenceById(command.relationId()))
                .conversationType(spectrum.conversationType())
                .conversationTypeIntro(spectrum.conversationTypeIntro())
                .stableRelationship(stableRelationshipCalculator.calculate(
                        attachment.secureAttachment(),
                        attachment.anxiousAttachment(),
                        attachment.avoidantAttachment()
                ))
                .preferenceEnergy(spectrum.preferenceEnergy())
                .reaction(spectrum.reaction())
                .replySpeed(spectrum.replySpeed())
                .participationRate(spectrum.participationRate())
                .expression(spectrum.expression())
                .isPublic(DEFAULT_PUBLIC)
                .build();
    }

    private AttachmentScoreEntity toAttachmentScore(
            ProfileEntity profile,
            ProfileCreateCommand.Attachment attachment
    ) {
        return AttachmentScoreEntity.builder()
                .profile(profile)
                .avoidantAttachment(attachment.avoidantAttachment())
                .anxiousAttachment(attachment.anxiousAttachment())
                .secureAttachment(attachment.secureAttachment())
                .build();
    }

    private WordAnalysisEntity toWordAnalysis(
            ProfileEntity profile,
            ProfileCreateCommand.WordHabit wordHabit
    ) {
        return WordAnalysisEntity.builder()
                .profile(profile)
                .questionRate(wordHabit.questionRate())
                .empathyDayAvg(wordHabit.empathyDayAvg())
                .lmaoRate(wordHabit.lmaoRate())
                .lolRate(wordHabit.lolRate())
                .observation(wordHabit.observation())
                .aiAnalysis(wordHabit.aiAnalysis())
                .build();
    }

    // 단어가 하나도 없는 결과도 유효하다. 그때는 INSERT를 하지 않는다.
    private void addWords(ProfileEntity profile, List<ProfileCreateCommand.Word> words) {
        if (words == null || words.isEmpty()) {
            return;
        }

        words.stream()
                .map(word -> WordCountEntity.builder()
                        .profile(profile)
                        .word(word.word())
                        .count(word.count())
                        .build())
                .forEach(profile::addWordCount);
    }
}
