package com.b204.datame.profile.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ConversationStyleTag {
    AVOIDANT("회피형", "갈등이나 감정 표현에서 거리를 두는 경향이 있어요."),
    ANXIOUS("불안형", "상대 반응과 관계 변화에 민감한 경향이 있어요."),
    SECURE("안정형", "감정을 비교적 솔직하게 표현하고 대화를 이어가는 경향이 있어요."),

    PRINCESS("공주형", "감정과 분위기를 섬세하게 살피며 부드럽게 대화를 이어가는 편이에요."),
    GENERAL("장군형", "주도적이고 솔직하게 핵심을 전달하며 대화를 이끄는 편이에요."),

    ANGEL("천사형", "상대의 감정에 공감하고 따뜻하게 반응하는 편이에요."),
    DEVIL("악마형", "감정보다 사실과 해결 방법을 중심으로 반응하는 편이에요."),

    RABBIT("토끼형", "메시지를 확인하면 비교적 빠르게 답장하는 편이에요."),
    TURTLE("거북이형", "생각을 정리한 뒤 여유 있게 답장하는 편이에요."),

    FACILITATOR("진행자형", "질문과 화제를 먼저 꺼내며 대화를 이끄는 편이에요."),
    AUDIENCE("청중형", "상대의 이야기를 듣고 반응하며 대화에 참여하는 편이에요."),

    EXPRESSIVE("풍부형", "사진, 영상, 이모티콘 등 다양한 표현을 자주 사용하는 편이에요."),
    RESERVED("과묵형", "텍스트 중심으로 간결하고 담백하게 표현하는 편이에요.");

    private final String label;
    private final String description;
}
