package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.AttachmentScoreEntity;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.domain.WordAnalysisEntity;
import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.dto.req.ProfileCreateCommand;
import com.b204.datame.profile.repository.AttachmentScoreRepository;
import com.b204.datame.profile.repository.ProfileRepository;
import com.b204.datame.profile.repository.WordAnalysisRepository;
import com.b204.datame.profile.repository.WordCountRepository;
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
    private final AttachmentScoreRepository attachmentScoreRepository;
    private final WordAnalysisRepository wordAnalysisRepository;
    private final WordCountRepository wordCountRepository;
    private final UserRepository userRepository;
    private final RelationTypeRepository relationTypeRepository;
    private final StableRelationshipCalculator stableRelationshipCalculator;

    // 분석 결과로 프로필과 딸린 세 테이블을 저장한다.
    // 한 트랜잭션으로 묶어야 애착 점수 없는 프로필 같은 반쪽 상태가 남지 않는다.
    @Transactional
    public Long create(ProfileCreateCommand command) {
        ProfileEntity profile = profileRepository.save(toProfile(command));

        attachmentScoreRepository.save(toAttachmentScore(profile, command.attachment()));
        wordAnalysisRepository.save(toWordAnalysis(profile, command.wordHabit()));
        saveWords(profile, command.words());

        return profile.getProfileId();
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
    private void saveWords(ProfileEntity profile, List<ProfileCreateCommand.Word> words) {
        if (words == null || words.isEmpty()) {
            return;
        }

        wordCountRepository.saveAll(
                words.stream()
                        .map(word -> WordCountEntity.builder()
                                .profile(profile)
                                .word(word.word())
                                .count(word.count())
                                .build())
                        .toList()
        );
    }
}
