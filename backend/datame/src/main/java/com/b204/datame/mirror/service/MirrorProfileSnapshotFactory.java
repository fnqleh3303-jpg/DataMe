package com.b204.datame.mirror.service;

import com.b204.datame.mirror.messaging.MirrorGenerationProfileSnapshot;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.repository.WordCountRepository;
import com.b204.datame.profile.service.CurrentProfileFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 질문 접수 시점의 최신 종합 프로필을 AI 작업용 불변 값으로 조립한다.
 *
 * <p>여기서 스냅샷은 별도 DB 행을 만드는 것이 아니라, 큐에 넣을 값을 복사한다는 뜻이다.
 * 작업 대기 중 새 프로필이 생성되더라도 이미 접수된 질문은 접수 당시 값을 사용한다.
 * 말투와 지식 검색은 FastAPI가 Qdrant에서 직접 수행하므로 이 클래스가 조회하지 않는다.</p>
 */
@Component
@RequiredArgsConstructor
public class MirrorProfileSnapshotFactory {

    private static final int MAX_WORD_HABITS = 10;

    private final CurrentProfileFinder currentProfileFinder;
    private final WordCountRepository wordCountRepository;

    @Transactional(readOnly = true)
    public MirrorGenerationProfileSnapshot create(long userId) {
        // 종합 프로필과 단어 빈도는 같은 profileId를 기준으로 묶어 전달한다.
        ProfileEntity profile = currentProfileFinder.findOverall(userId);

        // 분석 계약상 최대 100개이므로 기존 정렬 조회를 재사용하고 AI 입력에는 10개만 포함한다.
        List<String> wordHabits = wordCountRepository
                .findAllByProfile_ProfileIdOrderByCountDescWordAsc(profile.getProfileId())
                .stream()
                .limit(MAX_WORD_HABITS)
                .map(WordCountEntity::getWord)
                .toList();

        return new MirrorGenerationProfileSnapshot(
                profile.getConversationType(),
                new MirrorGenerationProfileSnapshot.Scores(
                        profile.getStableRelationship(),
                        profile.getPreferenceEnergy(),
                        profile.getReaction(),
                        profile.getReplySpeed(),
                        profile.getParticipationRate(),
                        profile.getExpression()
                ),
                wordHabits
        );
    }
}
