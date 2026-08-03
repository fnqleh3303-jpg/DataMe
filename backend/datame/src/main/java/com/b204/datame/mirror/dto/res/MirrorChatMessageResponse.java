package com.b204.datame.mirror.dto.res;

/** 나와의 AI 대화 상세 화면에 표시하는 저장 메시지다. */
public record MirrorChatMessageResponse(
        long messageId,
        String role,
        String content,
        long createdAt
) {
}
