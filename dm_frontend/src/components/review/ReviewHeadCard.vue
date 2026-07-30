<!--
  ReviewHeadCard = 대화 분석 결과 확인 맨 위 박스 (Figma 226:716 + 상단 제목 줄)

  예전에는 두 박스였다.
    · 제목 줄        — "친구들 사이에서의 나" + 대화 수 · 업데이트 날짜
    · DiscoveryCard  — 새로운 발견 (3색 그라데이션 카드)
  요청대로 하나로 합치고 그라데이션을 뺐다.
  겉모습은 같은 화면의 "대화 성향 스펙트럼" 카드와 같게 맞췄다.
  (내 프로필의 ProfileIdentityCard 와 같은 규칙 — 두 화면이 같은 모양이 된다)
-->
<script setup>
defineProps({
  // "친구들 사이에서의 나"
  title: { type: String, required: true },
  // "대화 12,480개 · 2026.07.20 업데이트"
  meta: { type: String, required: true },
  // 분석에서 나온 문장 (백엔드 연결 시 이 값만 바뀐다)
  headline: { type: String, required: true },
})
</script>

<template>
  <section class="card">
    <!-- ── 위: 제목 ─────────────────────────────── -->
    <header class="head">
      <p class="title">{{ title }}</p>
      <p class="meta">{{ meta }}</p>
    </header>

    <div class="divider" />

    <!-- ── 아래: 새로운 발견 ────────────────────── -->
    <div class="discovery">
      <p class="label">✦ 새로운 발견</p>
      <p class="headline">{{ headline }}</p>
      <p class="note">이 데이터에서 나타난 경향이에요. 대화 맥락에 따라 다를 수 있어요.</p>
    </div>
  </section>
</template>

<style scoped>
/* 같은 화면의 대화 성향 스펙트럼 카드와 같은 값 */
.card {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
}

/* ── 제목 ─────────────────────────────────── */
.head {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.title {
  font-size: 24px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.meta {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 한 박스 안에서 두 부분을 나누는 연한 선 */
.divider {
  height: 1px;
  background: var(--dm-border-violet-35);
}

/* ── 새로운 발견 ───────────────────────────── */
.discovery {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.label {
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.headline {
  font-size: 20px;
  font-weight: 700;
  line-height: 28px;
  color: var(--dm-brand-purple);
}
.note {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-muted);
}
</style>
