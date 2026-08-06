package com.b204.datame.analysis.dto.req;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

/**
 * FastAPI 워커가 보내는 분석 결과 콜백.
 *
 * 길이 상한은 profile 테이블 컬럼과 맞췄다. 넘치면 DB 절단 오류(500) 대신 400으로 막는다.
 * 계약에 없는 필드는 각 단계에서 거부한다. 조용히 버리면 AI가 필드를 추가한 걸 알 수 없다.
 */
@RequiredArgsConstructor
@Getter
public class AnalysisResultCallbackRequest {

    @NotNull(message = "jobId는 필수 입력 값입니다.")
    private Long jobId;

    @NotNull(message = "userId는 필수 입력 값입니다.")
    private Long userId;

    @NotNull(message = "relationId는 필수 입력 값입니다.")
    private Long relationId;

    @NotNull(message = "profile은 필수 입력 값입니다.")
    @Valid
    private Profile profile;

    @NotNull(message = "attachmentType은 필수 입력 값입니다.")
    @Valid
    private AttachmentType attachmentType;

    @NotNull(message = "wordAnalysis는 필수 입력 값입니다.")
    @Valid
    private WordAnalysis wordAnalysis;

    // 서버 레벨 요청 크기 제한이 없어 개수를 여기서 막는다.
    @NotNull(message = "wordCount는 필수 입력 값입니다.")
    @Size(max = 100, message = "wordCount는 100개를 넘을 수 없습니다.")
    @Valid
    private List<Word> wordCount;

    // 저장하지 않으므로 구조를 검증하지 않는다.
    // Spring에는 RSA 개인키가 없어 이 값을 복호화할 수단이 아예 없다.
    @NotNull(message = "encryptedItems는 필수 입력 값입니다.")
    private List<Object> encryptedItems;

    @NotNull(message = "sourceDeleted는 필수 입력 값입니다.")
    private Boolean sourceDeleted;

    @JsonAnySetter
    private void rejectUnknownField(String name, Object value) {
        throw new IllegalArgumentException("정의되지 않은 필드입니다: " + name);
    }

    /**
     * 대화 성향. 관계 안정성은 AI가 보내지 않아 서버가 애착 점수에서 계산한다.
     */
    @RequiredArgsConstructor
    @Getter
    public static class Profile {

        @NotBlank(message = "conversationType은 필수 입력 값입니다.")
        @Size(max = 30, message = "conversationType은 30자를 넘을 수 없습니다.")
        private String conversationType;

        @NotBlank(message = "conversationTypeIntro는 필수 입력 값입니다.")
        @Size(max = 100, message = "conversationTypeIntro는 100자를 넘을 수 없습니다.")
        private String conversationTypeIntro;

        @NotNull(message = "preferenceEnergy는 필수 입력 값입니다.")
        @Min(value = 0, message = "preferenceEnergy는 0 이상이어야 합니다.")
        @Max(value = 100, message = "preferenceEnergy는 100 이하여야 합니다.")
        private Integer preferenceEnergy;

        @NotNull(message = "reaction은 필수 입력 값입니다.")
        @Min(value = 0, message = "reaction은 0 이상이어야 합니다.")
        @Max(value = 100, message = "reaction은 100 이하여야 합니다.")
        private Integer reaction;

        @NotNull(message = "replySpeed는 필수 입력 값입니다.")
        @Min(value = 0, message = "replySpeed는 0 이상이어야 합니다.")
        @Max(value = 100, message = "replySpeed는 100 이하여야 합니다.")
        private Integer replySpeed;

        @NotNull(message = "participationRate는 필수 입력 값입니다.")
        @Min(value = 0, message = "participationRate는 0 이상이어야 합니다.")
        @Max(value = 100, message = "participationRate는 100 이하여야 합니다.")
        private Integer participationRate;

        @NotNull(message = "expression은 필수 입력 값입니다.")
        @Min(value = 0, message = "expression은 0 이상이어야 합니다.")
        @Max(value = 100, message = "expression은 100 이하여야 합니다.")
        private Integer expression;

        @JsonAnySetter
        private void rejectUnknownField(String name, Object value) {
            throw new IllegalArgumentException("profile에 정의되지 않은 필드입니다: " + name);
        }
    }

    @RequiredArgsConstructor
    @Getter
    public static class AttachmentType {

        @NotNull(message = "avoidantAttachment는 필수 입력 값입니다.")
        @Min(value = 0, message = "avoidantAttachment는 0 이상이어야 합니다.")
        @Max(value = 100, message = "avoidantAttachment는 100 이하여야 합니다.")
        private Integer avoidantAttachment;

        @NotNull(message = "anxiousAttachment는 필수 입력 값입니다.")
        @Min(value = 0, message = "anxiousAttachment는 0 이상이어야 합니다.")
        @Max(value = 100, message = "anxiousAttachment는 100 이하여야 합니다.")
        private Integer anxiousAttachment;

        @NotNull(message = "secureAttachment는 필수 입력 값입니다.")
        @Min(value = 0, message = "secureAttachment는 0 이상이어야 합니다.")
        @Max(value = 100, message = "secureAttachment는 100 이하여야 합니다.")
        private Integer secureAttachment;

        @JsonAnySetter
        private void rejectUnknownField(String name, Object value) {
            throw new IllegalArgumentException("attachmentType에 정의되지 않은 필드입니다: " + name);
        }
    }

    @RequiredArgsConstructor
    @Getter
    public static class WordAnalysis {

        @NotNull(message = "questionRate는 필수 입력 값입니다.")
        @Min(value = 0, message = "questionRate는 0 이상이어야 합니다.")
        @Max(value = 100, message = "questionRate는 100 이하여야 합니다.")
        private Integer questionRate;

        // 비율이 아니라 하루 평균 횟수다. 상한이 없다.
        @NotNull(message = "empathyDayAvg는 필수 입력 값입니다.")
        @Min(value = 0, message = "empathyDayAvg는 0 이상이어야 합니다.")
        private Integer empathyDayAvg;

        @NotNull(message = "lmaoRate는 필수 입력 값입니다.")
        @Min(value = 0, message = "lmaoRate는 0 이상이어야 합니다.")
        @Max(value = 100, message = "lmaoRate는 100 이하여야 합니다.")
        private Integer lmaoRate;

        @NotNull(message = "lolRate는 필수 입력 값입니다.")
        @Min(value = 0, message = "lolRate는 0 이상이어야 합니다.")
        @Max(value = 100, message = "lolRate는 100 이하여야 합니다.")
        private Integer lolRate;

        @NotBlank(message = "observation은 필수 입력 값입니다.")
        @Size(max = 150, message = "observation은 150자를 넘을 수 없습니다.")
        private String observation;

        @NotBlank(message = "aiAnalysis는 필수 입력 값입니다.")
        @Size(max = 150, message = "aiAnalysis는 150자를 넘을 수 없습니다.")
        private String aiAnalysis;

        @JsonAnySetter
        private void rejectUnknownField(String name, Object value) {
            throw new IllegalArgumentException("wordAnalysis에 정의되지 않은 필드입니다: " + name);
        }
    }

    @RequiredArgsConstructor
    @Getter
    public static class Word {

        @NotBlank(message = "word는 필수 입력 값입니다.")
        @Size(max = 30, message = "word는 30자를 넘을 수 없습니다.")
        private String word;

        @NotNull(message = "count는 필수 입력 값입니다.")
        @Min(value = 0, message = "count는 0 이상이어야 합니다.")
        private Integer count;

        @JsonAnySetter
        private void rejectUnknownField(String name, Object value) {
            throw new IllegalArgumentException("wordCount에 정의되지 않은 필드입니다: " + name);
        }
    }
}
