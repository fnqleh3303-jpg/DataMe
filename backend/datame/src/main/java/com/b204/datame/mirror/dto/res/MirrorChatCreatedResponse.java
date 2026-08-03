package com.b204.datame.mirror.dto.res;

/** 새 대화와 최초 AI 생성 작업이 접수된 결과다. */
public record MirrorChatCreatedResponse(
        long mirrorChatId,
        String title,
        long userMessageId
) {
}
