package com.b204.datame.mirror.domain;

import java.util.Objects;

/**
 * 메타 HASH와 사용자 ZSET 점수를 조합한 채팅 목록 조회 모델이다.
 * 읽지 않음 상태는 별도 가변 필드로 저장하지 않고 두 시각을 비교해 계산한다.
 */
public record MirrorChatSummary(
        MirrorChatMeta meta,
        long lastMessageAt
) {

    public MirrorChatSummary {
        Objects.requireNonNull(meta, "meta는 필수입니다.");
        if (lastMessageAt < meta.createdAt()) {
            throw new IllegalArgumentException("lastMessageAt은 createdAt보다 빠를 수 없습니다.");
        }
    }

    public boolean hasUnread() {
        return lastMessageAt > meta.lastViewedAt();
    }
}
