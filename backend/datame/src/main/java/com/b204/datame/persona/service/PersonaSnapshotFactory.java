package com.b204.datame.persona.service;

import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.persona.messaging.PersonaSnapshot;
import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.WordCountRepository;
import com.b204.datame.profile.service.CurrentProfileFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 질문 접수 시점의 주인 종합 프로필을 AI 요청용 불변 값으로 조립한다.
 *
 * <p>여기서 스냅샷은 별도 DB 행을 만드는 것이 아니라, AI에 실어 보낼 값을 복사한다는 뜻이다.
 * 스트리밍 도중 주인의 새 프로필이 생성되더라도 이미 시작한 답변은 접수 당시 값을 사용한다.</p>
 *
 * <p>말투와 지식 검색은 FastAPI가 Qdrant에서 직접 수행하므로 이 클래스가 조회하지 않는다.
 * 관계별 프로필도 읽지 않는다. AI 계약의 {@code persona.spectrum}이 하나뿐이고, 관계별 차이는
 * {@code relationIds} 배열로 전달해 FastAPI가 검색 필터로 반영한다.</p>
 */
@Component
@RequiredArgsConstructor
public class PersonaSnapshotFactory {

    // 프롬프트 길이를 예측 가능하게 두려고 우리 쪽에서 정한 개수 상한이다.
    private static final int MAX_WORD_HABITS = 10;

    // AI 계약이 항목당 10자로 제한한다. mirror는 30자를 허용하므로 그 스냅샷을 재사용할 수 없다.
    private static final int MAX_WORD_HABIT_LENGTH = 10;

    private final CurrentProfileFinder currentProfileFinder;
    private final WordCountRepository wordCountRepository;

    /**
     * 주인의 최신 종합 프로필과 말버릇을 읽어 {@code persona} 객체를 만든다.
     *
     * @param ownerId 페르소나 주인의 식별자. 방문자가 아니다.
     * @throws PersonaException 주인의 종합 프로필이 없으면(422)
     */
    @Transactional(readOnly = true)
    public PersonaSnapshot create(Long ownerId) {
        ProfileEntity profile = findOverallProfile(ownerId);

        // 분석 계약상 최대 100개이므로 기존 정렬 조회를 재사용한다. 길이로 걸러낸 뒤에 개수를
        // 자르는 순서가 중요하다. 먼저 10개를 자르면 그 안에 긴 단어가 섞여 실제로 전달되는
        // 말버릇이 몇 개 남을지 알 수 없다.
        List<String> wordHabits = wordCountRepository
                .findAllByProfile_ProfileIdOrderByCountDescWordAsc(profile.getProfileId())
                .stream()
                .map(WordCountEntity::getWord)
                .filter(this::isSendableWordHabit)
                .limit(MAX_WORD_HABITS)
                .toList();

        try {
            return new PersonaSnapshot(
                    profile.getConversationType(),
                    new PersonaSnapshot.Spectrum(
                            profile.getStableRelationship(),
                            profile.getPreferenceEnergy(),
                            profile.getReaction(),
                            profile.getReplySpeed(),
                            profile.getParticipationRate(),
                            profile.getExpression()
                    ),
                    wordHabits
            );
        } catch (IllegalArgumentException exception) {
            // 대화 유형이 비어 있으면 주인의 분석이 덜 끝난 상태다. 방문자 잘못이 아니므로 422로 알린다.
            throw new PersonaException(PersonaErrorCode.OWNER_PROFILE_NOT_FOUND, exception);
        }
    }
    /**
     * 주인의 최신 종합 프로필을 읽는다.
     *
     * <p>공개 관계 검증({@code PersonaPublicRelationProvider})을 통과했더라도 종합 프로필이 없을
     * 수 있다. 실패 원인을 방문자 쪽 문제로 보이게 하지 않도록 주인의 분석 미완료로 바꿔 전달한다.</p>
     */
    private ProfileEntity findOverallProfile(Long ownerId) {
        try {
            return currentProfileFinder.findOverall(ownerId);
        } catch (ProfileException exception) {
            throw new PersonaException(PersonaErrorCode.OWNER_PROFILE_NOT_FOUND, exception);
        }
    }

    /**
     * AI 계약을 통과할 수 있는 말버릇만 남긴다.
     *
     * <p>10자를 넘는 단어를 그대로 실으면 요청 전체가 거부된다. 답변을 못 만드는 것보다 긴 단어
     * 몇 개를 빼는 편이 낫다.</p>
     */
    private boolean isSendableWordHabit(String word) {
        if (word == null || word.isBlank()) {
            return false;
        }
        // 이모지처럼 두 칸을 차지하는 문자를 한 글자로 세어 계약의 maxLength와 같은 기준으로 맞춘다.
        return word.codePointCount(0, word.length()) <= MAX_WORD_HABIT_LENGTH;
    }
}
