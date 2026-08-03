package com.b204.datame.mirror.dto.res;

/**
 * 나와의 AI 대화 목록에서 한 대화를 표현하는 응답이다.
 *
 * <p>preview는 Redis에 중복 저장하지 않고 조회 시점의 최신 메시지로 만든다.
 * lastMessageAt은 epoch milliseconds이며, 사용자 채팅 ZSET의 정렬 점수와 같다.</p>
 */
public record MirrorChatSummaryResponse(
        long mirrorChatId,
        String title,
        String preview,
        long lastMessageAt,
        boolean hasUnread
) {
}
