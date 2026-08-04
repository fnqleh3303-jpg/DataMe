package com.b204.datame.profile.service;

import com.b204.datame.profile.domain.ProfileEntity;
import com.b204.datame.profile.domain.WordAnalysisEntity;
import com.b204.datame.profile.domain.WordCountEntity;
import com.b204.datame.profile.dto.res.WordHabitsResponseDto;
import com.b204.datame.profile.dto.res.WordHabitsResponseDto.WordAnalysisResponse;
import com.b204.datame.profile.dto.res.WordHabitsResponseDto.WordCountResponse;
import com.b204.datame.profile.exception.ProfileErrorCode;
import com.b204.datame.profile.exception.ProfileException;
import com.b204.datame.profile.repository.WordAnalysisRepository;
import com.b204.datame.profile.repository.WordCountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WordHabitQueryService {

    private static final int MAX_WORD_LENGTH = 30;

    private final CurrentProfileFinder currentProfileFinder;
    private final WordAnalysisRepository wordAnalysisRepository;
    private final WordCountRepository wordCountRepository;

    public WordHabitsResponseDto getWordHabits(Long userId, Long relationId) {
        return toWordHabits(currentProfileFinder.findByRelationId(userId, relationId));
    }

    /** 현재·과거 프로필 모두 저장된 profileId를 기준으로 동일한 말습관 상세를 조회한다. */
    public WordHabitsResponseDto toWordHabits(ProfileEntity profile) {
        WordAnalysisEntity analysis = wordAnalysisRepository
                .findByProfile_ProfileId(profile.getProfileId())
                .orElseThrow(() -> new ProfileException(ProfileErrorCode.PROFILE_DETAIL_NOT_FOUND));
        List<WordCountEntity> words = wordCountRepository
                .findAllByProfile_ProfileIdOrderByCountDescWordAsc(profile.getProfileId());

        validateAnalysis(analysis);
        words.forEach(this::validateWord);

        return new WordHabitsResponseDto(
                profile.getProfileId(),
                profile.getRelation().getId(),
                profile.getRelation().getRelationType(),
                new WordAnalysisResponse(
                        analysis.getQuestionRate(),
                        analysis.getEmpathyDayAvg(),
                        analysis.getLmaoRate(),
                        analysis.getLolRate(),
                        analysis.getObservation(),
                        analysis.getAiAnalysis()
                ),
                words.stream()
                        .map(word -> new WordCountResponse(word.getWord(), word.getCount()))
                        .toList()
        );
    }

    private void validateAnalysis(WordAnalysisEntity analysis) {
        validateRate(analysis.getQuestionRate());
        validateRate(analysis.getLmaoRate());
        validateRate(analysis.getLolRate());
        if (analysis.getEmpathyDayAvg() < 0) {
            throw invalidDetail();
        }
        validateText(analysis.getObservation());
        validateText(analysis.getAiAnalysis());
    }

    private void validateWord(WordCountEntity word) {
        String value = word.getWord();
        if (value == null
                || value.isBlank()
                || !value.equals(value.strip())
                || value.codePointCount(0, value.length()) > MAX_WORD_LENGTH
                || word.getCount() < 0) {
            throw invalidDetail();
        }
    }

    private void validateRate(int rate) {
        if (rate < 0 || rate > 100) {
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
