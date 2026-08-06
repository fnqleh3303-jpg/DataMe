<!--
  HomeCard = 홈 화면 카드들의 공통 껍데기
  시안: 서비스 흐름도 디자인 안 / design_handoff_home_layout

  제목 줄(왼쪽 kicker + 오른쪽 액션) + 본문 슬롯으로 이뤄진다.

  겉모습 (시안 값 → 토큰)
    --dm-surface-white-55 / --dm-border-violet-40 / radius 20 / blur(14px)
    padding — 본문 열 24/26, 오른쪽 레일 20/22 (rail prop 으로 가른다)

  제목(kicker)은 12px · 700 · 자간 0.08em · 브랜드 보라다.
  급한 카드(공개 요청)는 tone="coral" 로 kicker 색만 코랄로 바꾼다.

  to 를 주면 카드 전체가 링크가 된다.
  actionLabel + actionTo 면 제목 오른쪽에 "전체 보기 ›" 가 붙는다.
  #action 슬롯을 쓰면 그 자리에 조작(정렬 토글 등)을 넣을 수 있다.
-->
<script setup>
defineProps({
  title: { type: String, default: '' },
  // 제목 오른쪽 보조 문구 (예: '누르면 바로 대화가 시작돼요')
  desc: { type: String, default: '' },
  actionLabel: { type: String, default: '' },
  actionTo: { type: String, default: '' },
  // 카드 전체를 링크로 만들 때
  to: { type: String, default: '' },
  // kicker 색 — 'violet'(기본) | 'coral'(지금 답해야 하는 것)
  tone: { type: String, default: 'violet' },
  // 오른쪽 레일에 놓이는 카드 (패딩이 조금 좁다)
  rail: { type: Boolean, default: false },
  /*
    줄이 여러 개 쌓이는 목록 카드 (친구의 공유 대화 · 친구 프로필 갱신).
    좌우 여백을 줄여 항목이 카드 가장자리에 가깝게 붙는다.
    (다른 카드와 같은 26px 을 주면 아바타가 벽에서 너무 떨어져 보인다)
  */
  list: { type: Boolean, default: false },
})
</script>

<template>
  <component
    :is="to ? 'RouterLink' : 'section'"
    :to="to || undefined"
    class="card"
    :class="{ link: to, rail, list }"
  >
    <header v-if="title || actionLabel || $slots.action" class="head">
      <p class="kicker" :class="tone">{{ title }}</p>

      <!-- 제목 오른쪽 — 보조 문구 → 조작 → 링크 순으로 자리를 준다 -->
      <p v-if="desc" class="desc">{{ desc }}</p>

      <slot v-if="$slots.action" name="action" />

      <RouterLink v-else-if="actionLabel && actionTo && !to" :to="actionTo" class="action">
        {{ actionLabel }} ›
      </RouterLink>
      <span v-else-if="actionLabel" class="action">{{ actionLabel }} ›</span>
    </header>

    <div class="body">
      <slot />
    </div>
  </component>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 24px 26px;
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 20px;
  backdrop-filter: blur(14px);
}
/* 오른쪽 레일 카드는 조금 좁게 */
.card.rail {
  gap: 12px;
  padding: 20px 22px;
}
/* 목록 카드는 좌우를 더 좁게 (rail 뒤에 두어 레일에서도 이 값이 이긴다) */
.card.list {
  padding-left: 14px;
  padding-right: 14px;
}
.card.link {
  transition:
    transform 0.25s cubic-bezier(0.22, 1, 0.36, 1),
    border-color 0.25s ease;
}
.card.link:hover {
  transform: translateY(-3px);
  border-color: var(--dm-border-violet-45);
}

.head {
  display: flex;
  align-items: center;
  gap: 10px;
}
/* 시안 kicker — 12px · 700 · 자간 0.08em */
.kicker {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
}
/* 지금 답해야 하는 카드만 코랄 (액션 필요 표시) */
.kicker.coral {
  color: var(--dm-red-62);
}

.desc {
  flex: 1;
  min-width: 0;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

/* 액션은 오른쪽 끝으로 (보조 문구가 없어도 밀려간다) */
.action,
.head :slotted(*) {
  margin-left: auto;
}
.action {
  flex-shrink: 0;
  font-size: 12.5px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
}
a.action:hover {
  text-decoration: underline;
}

.body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

@media (prefers-reduced-motion: reduce) {
  .card.link:hover {
    transform: none;
  }
}
</style>
