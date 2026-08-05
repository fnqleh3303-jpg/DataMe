package com.b204.datame.persona.messaging;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * 방문자 메시지 하나를 Spring에서 FastAPI로 전달하는 요청 본문이다.
 *
 * <p>AI 스키마가 {@code additionalProperties: false}이므로 정의되지 않은 필드가 하나라도 섞이면
 * 요청 전체가 거부된다. 필드를 추가하기 전에 계약 문서를 먼저 고쳐야 한다.</p>
 *
 * <p>{@code relationId}는 이름이 단수이지만 값은 배열이다. 주인이 공개한 관계 ID를 한 번에 모두
 * 보내고, FastAPI가 이 값으로 Qdrant의 지식·말투 청크를 필터링한다. 빈 배열은 보내지 않는다.
 * 공개한 관계가 없으면 대화 자체가 성립하지 않기 때문이다.</p>
 *
 * <p>{@code ownerId}는 페르소나 주인이며 방문자와 다르다. mirror의 {@code userId}와 같은 자리이지만
 * 가리키는 사람이 다르므로 조립할 때 방문자 ID를 넣지 않도록 주의해야 한다.</p>
 */
public record PersonaAiChatRequest(
        long userMessageId,
        long chatId,
        long ownerId,
        List<Long> relationId,
        String question,
        Relation relation,
        Visitor visitor,
        PersonaSnapshot persona,
        List<PersonaHistoryMessage> history
) {

    private static final int MAX_HISTORY_SIZE = 10;
    private static final int MAX_QUESTION_LENGTH = 2_000;

    public PersonaAiChatRequest {
        requirePositive(userMessageId, "userMessageId");
        requirePositive(chatId, "chatId");
        requirePositive(ownerId, "ownerId");

        // 계약의 minItems가 1이다. 공개 관계가 없는 상태는 여기까지 오기 전에 걸러야 한다.
        if (relationId == null || relationId.isEmpty()) {
            throw new IllegalArgumentException("relationId must contain at least one item.");
        }
        relationId = List.copyOf(relationId);
        for (Long id : relationId) {
            if (id == null || id <= 0) {
                throw new IllegalArgumentException("relationId items must be positive.");
            }
        }

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question is required.");
        }
        if (question.codePointCount(0, question.length()) > MAX_QUESTION_LENGTH) {
            throw new IllegalArgumentException("question cannot exceed 2000 characters.");
        }

        Objects.requireNonNull(relation, "relation is required.");
        Objects.requireNonNull(visitor, "visitor is required.");
        Objects.requireNonNull(persona, "persona is required.");

        // 빈 history는 계약상 유효하다. 첫 질문이면 이전 대화가 없다.
        if (history == null || history.size() > MAX_HISTORY_SIZE) {
            throw new IllegalArgumentException("history must contain at most 10 items.");
        }
        history = List.copyOf(history);
    }

    /**
     * 방문자가 입력한 관계 설명이다.
     *
     * <p>자연어 원문이므로 FastAPI가 프롬프트에서 데이터로 격리한다. 고정 코드로 변환하지 않는다.</p>
     */
    public record Relation(
            String relationName,

            // 레코드 컴포넌트 이름이 그대로 JSON 키가 되지만, 계약과 어긋나면 요청이 거부되는
            // 자리라서 bean 이름 규칙에 맡기지 않고 명시한다.
            @JsonProperty("isCustom") boolean isCustom
    ) {

        private static final int MAX_RELATION_NAME_LENGTH = 100;

        public Relation {
            if (relationName == null || relationName.isBlank()) {
                throw new IllegalArgumentException("relationName is required.");
            }
            if (relationName.codePointCount(0, relationName.length()) > MAX_RELATION_NAME_LENGTH) {
                throw new IllegalArgumentException("relationName cannot exceed 100 characters.");
            }
        }
    }

    /**
     * 방문자의 표시 정보다.
     *
     * <p>익명 대화에서는 {@code displayName}이 반드시 null이어야 한다. 계약이 강제하지는 않지만,
     * 이름이 실려 나가면 프롬프트를 통해 방문자가 누구인지 드러난다.</p>
     */
    public record Visitor(
            @JsonProperty("isAnonymous") boolean isAnonymous,
            String displayName
    ) {

        private static final int MAX_DISPLAY_NAME_LENGTH = 40;

        public Visitor {
            if (isAnonymous && displayName != null) {
                throw new IllegalArgumentException("displayName must be null for an anonymous visitor.");
            }
            if (displayName != null) {
                if (displayName.isBlank()) {
                    throw new IllegalArgumentException("displayName cannot be blank.");
                }
                if (displayName.codePointCount(0, displayName.length()) > MAX_DISPLAY_NAME_LENGTH) {
                    throw new IllegalArgumentException("displayName cannot exceed 40 characters.");
                }
            }
        }

        public static Visitor anonymous() {
            return new Visitor(true, null);
        }

        public static Visitor named(String displayName) {
            return new Visitor(false, displayName);
        }
    }

    private static void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be positive.");
        }
    }
}
