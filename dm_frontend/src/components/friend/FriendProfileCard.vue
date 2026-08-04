<!--
  FriendProfileCard = 공개 프로필 박스 (8-2 의 왼쪽 박스)
  Figma: 8-2. 내 친구 공개 프로필 (Relationship Prism) — 원본(흑백) 107:1616

  두 곳에서 같은 부품을 쓴다.
    · 8-2  /friends/:id — 친구의 공개 프로필을 볼 때
    · 9    /share       — 내 프로필이 상대에게 어떻게 보이는지 미리 볼 때
  같은 부품이라 미리보기가 실제로 보이는 모습과 어긋날 수 없다.

  화면마다 다른 부분은 슬롯과 prop 으로 뺐다.
    · actions 슬롯 — 이름 오른쪽 버튼 (친구 화면의 팔로우 · 메시지 전송)
    · footer 슬롯  — 아래 큰 버튼 (친구 화면의 궁합 보기)
    · views/activeView — 박스 안 관계 버튼. 비워두면 버튼이 없다
      (9 번 화면은 관계를 페이지 위쪽에서 고르므로 비워둔다)

  ⚠️ 시안의 안쪽 노드 트리는 읽지 못했다 (Figma MCP 호출 한도).
     확보한 재료는 FriendProfileView 주석에 정리해 뒀다.
-->
<script setup>
import avatarDefault from '@/assets/icons/avatar-default.svg'
import RelationBadge from '@/components/friend/RelationBadge.vue'
import WordCloudField from '@/components/word/WordCloudField.vue'

defineProps({
  name: { type: String, required: true },
  // 프로필 사진 URL — 없으면 기본 이미지
  imageUrl: { type: String, default: '' },
  // 이름 아래 닉네임 (@juju). 비우면 줄을 그리지 않는다
  nickname: { type: String, default: '' },
  // 이름 옆 배지. 비우면 배지가 없다
  badge: { type: String, default: '' },
  // { headline, traitNote, axes: [{ label, score, type }], words }
  view: { type: Object, required: true },
  // 박스 안 관계 버튼 [{ key, label }] — 비우면 버튼을 그리지 않는다
  views: { type: Array, default: () => [] },
  activeView: { type: String, default: '' },
  // 맨 아래 고지문
  disclaimer: { type: Boolean, default: true },
})

defineEmits(['update:activeView'])
</script>

<template>
  <section class="profile">
    <header class="ident">
      <img :src="imageUrl || avatarDefault" alt="" class="avatar" />
      <div class="who">
        <p class="name-row">
          <span class="name">{{ name }}</span>
          <RelationBadge v-if="badge" :relation="badge" />
          <span v-if="$slots.actions" class="name-actions">
            <slot name="actions" />
          </span>
        </p>
        <!-- @ 는 화면에서만 붙인다 (서버가 주는 nickname 에는 없다) -->
        <p v-if="nickname" class="handle">@{{ nickname }}</p>
      </div>
    </header>

    <!-- 관계별로 보기 (시안 Seg · SegTab 자리) -->
    <div v-if="views.length" class="seg" role="tablist" aria-label="관계별로 보기">
      <button
        v-for="item in views"
        :key="item.key"
        type="button"
        role="tab"
        class="seg-tab"
        :class="{ active: activeView === item.key }"
        :aria-selected="activeView === item.key"
        @click="$emit('update:activeView', item.key)"
      >
        {{ item.label }}
      </button>
    </div>

    <p class="section-title">✦ AI 한마디</p>
    <div class="comment">
      <p class="headline">{{ view.headline }}</p>
      <p class="comment-note">{{ view.traitNote }}</p>
    </div>

    <p class="section-title">● 대표 성향</p>
    <div class="traits">
      <ul class="axes">
        <li v-for="axis in view.axes" :key="axis.label" class="axis">
          <span class="axis-label">{{ axis.label }}</span>
          <span class="track">
            <span class="fill" :style="{ width: `${axis.score}%` }" />
          </span>
          <span class="axis-score">{{ axis.score }}</span>
        </li>
      </ul>
      <!--
        칩은 위 축과 짝이다. 축마다 서버가 고른 대화 유형(dominantTag)을 보여준다.
        · 공감 반응   → 천사형 / 악마형
        · 표현 풍부도 → 풍부형 / 과묵형
        · 답장 속도   → 토끼형 / 거북이형
      -->
      <ul class="chips">
        <li v-for="axis in view.axes" :key="axis.label" class="chip">{{ axis.type }}</li>
      </ul>
    </div>

    <!-- 내 프로필 화면과 같은 단어 구름 (글자가 천천히 떠다닌다) -->
    <p class="section-title">◎ 자주 쓰는 단어</p>
    <div class="word-box">
      <WordCloudField :words="view.words ?? []" :width="null" :height="150" :count-size="8" />
    </div>

    <slot name="footer" />

    <p v-if="disclaimer" class="disclaimer">
      실제 인물이 아닌 대화 데이터를 기반으로 만든 AI 프로필입니다.
    </p>
  </section>
</template>

<style scoped>
.profile {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 24px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 16px;
  background: var(--dm-surface-white-65);
}

/* ── 신분 ─────────────────────────────────── */
.ident {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 8px;
}
.avatar {
  display: block;
  flex-shrink: 0;
  width: 72px;
  height: 72px;
  /* 실제 사진이 들어와도 기본 이미지처럼 원형으로 */
  border-radius: 50%;
  object-fit: cover;
}
.who {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.name-row {
  display: flex;
  align-items: center;
  /* 자리가 좁아지면 버튼이 아래 줄로 내려간다 (이름이 뭉개지지 않게) */
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}
.name {
  font-size: 22px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
/* 이름 아래 닉네임 — 이름보다 작고 옅게 */
.handle {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}
.name-actions {
  margin-left: auto;
  display: flex;
  flex-shrink: 0;
  gap: 6px;
}

/* ── 관계별로 보기 (시안 Seg #f2f2f2) ───────── */
.seg {
  display: flex;
  gap: 2px;
  margin-bottom: 4px;
  padding: 3px;
  border-radius: 10px;
  background: var(--dm-surface-violet-12);
}
.seg-tab {
  flex: 1;
  min-width: 0;
  padding: 8px 10px;
  border: none;
  border-radius: 7px;
  background: transparent;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.24s ease,
    color 0.24s ease;
}
.seg-tab:hover:not(.active) {
  color: var(--dm-brand-purple);
}
.seg-tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
}

/* 시안의 섹션 이름은 박스 바깥의 작은 회색 글자였다 */
.section-title {
  margin-top: 8px;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/*
  ── AI 한마디 ───────────────────────────────
  시안은 어두운 카드(#111111)였고 한때 브랜드 그라데이션을 썼지만,
  요청대로 그라데이션을 뺐다. 아래 "대표 성향"·"대화 속 역할" 박스와 같은 모양이다.
  (내 프로필 5-1 의 AI 한마디와도 같은 규칙 — 제목만 보라로 강조)
*/
.comment {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
}
.headline {
  font-size: 19px;
  font-weight: 700;
  line-height: 26px;
  color: var(--dm-brand-purple);
}
.comment-note {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-muted);
}

/* ── 대표 성향 ─────────────────────────────── */
.traits,
/* 단어 구름 — 대표 성향 박스와 같은 모양 */
.word-box {
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
}

/* 축 막대 아래에 유형 칩이 오도록 세로로 쌓는다 */
.traits {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.chip {
  padding: 6px 12px;
  border-radius: 999px;
  background: var(--dm-surface-violet-16);
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
}

.axes {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.axis {
  display: flex;
  align-items: center;
  gap: 12px;
}
.axis-label {
  flex-shrink: 0;
  width: 76px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.track {
  flex: 1;
  min-width: 0;
  height: 6px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
/* 관계를 바꾸면 막대가 부드럽게 자란다 */
.fill {
  display: block;
  height: 6px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
.axis-score {
  flex-shrink: 0;
  width: 24px;
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  text-align: right;
}

.disclaimer {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

@media (prefers-reduced-motion: reduce) {
  .seg-tab,
  .fill {
    transition: none;
  }
}
</style>
