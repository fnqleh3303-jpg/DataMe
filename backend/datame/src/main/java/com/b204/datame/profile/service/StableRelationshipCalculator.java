package com.b204.datame.profile.service;

import org.springframework.stereotype.Component;

/**
 * 관계 안정성 점수 계산.
 *
 * 대화 성향 6축 중 관계 안정성만 AI가 보내주지 않는다.
 * 애착 3점수에서 서버가 계산해 채운다.
 */
@Component
public class StableRelationshipCalculator {

    private static final int MAX_SCORE = 100;

    private static final int ATTACHMENT_COUNT = 3;

    // 관계 안정성은 높을수록 좋은 지표다.
    // 안정 애착은 같은 방향이라 그대로 쓰고, 불안·회피 애착은 반대 방향이라
    // 100에서 뺀 값으로 뒤집은 뒤 세 점수의 평균을 낸다.
    //
    // 예: 안정 58, 불안 24, 회피 18
    //     → (58 + (100 - 24) + (100 - 18)) / 3 = 216 / 3 = 72
    public int calculate(int secureAttachment, int anxiousAttachment, int avoidantAttachment) {
        int aligned = secureAttachment
                + (MAX_SCORE - anxiousAttachment)
                + (MAX_SCORE - avoidantAttachment);

        // 나누어떨어지지 않을 때 버리면 실제보다 낮게 나오므로 반올림한다.
        return (int) Math.round((double) aligned / ATTACHMENT_COUNT);
    }
}
