package com.b204.datame.public_chat.ai;

/** AI가 반환하는 공개 대화 제목·요약이다. 값은 수정하지 않고 계약만 검증한다. */
public record PublicChatSummaryResponse(
        long publicRequestId,
        String title,
        String summary
) {
    private static final int MAX_TITLE_LENGTH = 40;
    private static final int MAX_SUMMARY_LENGTH = 120;

    public PublicChatSummaryResponse {
        if (publicRequestId <= 0) {
            throw new IllegalArgumentException("publicRequestId는 양수여야 합니다.");
        }
        requireGeneratedText(title, MAX_TITLE_LENGTH, "title");
        requireGeneratedText(summary, MAX_SUMMARY_LENGTH, "summary");
    }

    private static void requireGeneratedText(String value, int maxLength, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "은 필수입니다.");
        }
        if (value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException(field + "은 " + maxLength + "자를 초과할 수 없습니다.");
        }
        if (value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(field + "에 제어문자를 포함할 수 없습니다.");
        }
    }
}
