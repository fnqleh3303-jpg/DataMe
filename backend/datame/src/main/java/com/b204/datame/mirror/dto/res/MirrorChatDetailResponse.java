package com.b204.datame.mirror.dto.res;

import com.b204.datame.mirror.domain.MirrorGenerationStatus;

import java.util.List;

/** 대화 메타데이터, 생성 상태와 한 페이지의 메시지를 묶은 상세 응답이다. */
public record MirrorChatDetailResponse(
        long mirrorChatId,
        String title,
        long createdAt,
        long lastViewedAt,
        Long activeUserMessageId,
        MirrorGenerationStatus generationStatus,
        List<MirrorChatMessageResponse> messages
) {

    public MirrorChatDetailResponse {
        messages = List.copyOf(messages);
    }
}
