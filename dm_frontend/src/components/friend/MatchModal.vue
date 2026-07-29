<!--
  MatchModal = 친구와의 궁합 — 가운데 뜨는 모달
  Figma: 8-7. 친구와의 궁합 (Relationship Prism) — 원본(흑백) 107:1833

  ⚠️ 시안의 안쪽 구조는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료만 옮겼다.
       · 프레임 1200×900, Body 1200×900 (좁은 상자가 아니라 화면 전체를 쓰는 구성)
       · 글: "나와 민주의 궁합"(#aaaaaa),
              "공감의 결은 비슷하고, 민주가 대화에 유머를 더해줘요."(#c8c8c8)
       · 색: Match Banner #eef7f0(연한 초록) / Track #dddddd + Fill #f2b84b(호박색) /
              Bar #111111 90% / Traits · Spectrum #f6f6f6
     ⚠️ 8-7 은 시안에서 모달이 아니라 화면 전체를 쓰는 구성이라 폭 기준이 없다.
        요청대로 모달로 만들면서 같은 계열의 8-4 Modal 폭(680)을 썼다.
     ⚠️ 시안 Fill 의 호박색(#f2b84b)은 Prism 팔레트에 없는 색이라
        다른 화면과 같은 브랜드 그라데이션으로 옮겼다.

  ⚠️ 점수는 두 사람의 축 점수 차이로 계산한다 (임의의 숫자를 박지 않으려고).
     차이가 작을수록 높다 — 100 - (축별 차이의 평균).
-->
<script setup>
import { computed } from 'vue'
import BaseModal from '@/components/common/BaseModal.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  name: { type: String, required: true },
  // 친구 점수 [{ label, score }]
  friendAxes: { type: Array, required: true },
  // 내 점수 [{ label, score }] — 라벨이 같은 것끼리 짝지어 비교한다
  myAxes: { type: Array, required: true },
  // "공감의 결은 비슷하고, 민주가 대화에 유머를 더해줘요."
  summary: { type: String, required: true },
})

defineEmits(['close'])

const rows = computed(() =>
  props.friendAxes.map((axis) => {
    const mine = props.myAxes.find((item) => item.label === axis.label)?.score ?? 0
    return { label: axis.label, mine, theirs: axis.score, gap: Math.abs(mine - axis.score) }
  }),
)

const score = computed(() => {
  if (!rows.value.length) return 0
  const avgGap = rows.value.reduce((sum, row) => sum + row.gap, 0) / rows.value.length
  return Math.round(100 - avgGap)
})

const grade = computed(() => {
  if (score.value >= 90) return '아주 잘 맞아요'
  if (score.value >= 75) return '잘 맞는 편이에요'
  if (score.value >= 60) return '무난해요'
  return '결이 조금 달라요'
})

// 가장 닮은 축 / 가장 다른 축
const closest = computed(() =>
  rows.value.reduce((best, row) => (row.gap < best.gap ? row : best), rows.value[0]),
)
const farthest = computed(() =>
  rows.value.reduce((worst, row) => (row.gap > worst.gap ? row : worst), rows.value[0]),
)
</script>

<template>
  <BaseModal :open="open" :width="680" :title="`나와 ${name}의 궁합`" @close="$emit('close')">
    <!-- 시안 Match Banner (#eef7f0 연한 초록) -->
    <section class="banner">
      <div class="score-box">
        <p class="score">{{ score }}<span class="unit">점</span></p>
        <p class="grade">{{ grade }}</p>
      </div>
      <div class="gauge-box">
        <div class="gauge">
          <div class="gauge-fill" :style="{ width: `${score}%` }" />
        </div>
        <p class="banner-note">{{ summary }}</p>
      </div>
    </section>

    <p class="section-title">● 축별로 비교하면</p>
    <ul class="rows">
      <li v-for="row in rows" :key="row.label" class="row">
        <div class="top">
          <span class="row-label">{{ row.label }}</span>
          <span class="vals">
            <span class="val">나 {{ row.mine }}</span>
            <span class="val theirs">{{ name }} {{ row.theirs }}</span>
            <span class="gap" :class="{ near: row.gap <= 5 }">차이 {{ row.gap }}</span>
          </span>
        </div>
        <div class="bars">
          <div class="bar-group">
            <span class="bar-label">나</span>
            <div class="track"><div class="fill mine" :style="{ width: `${row.mine}%` }" /></div>
          </div>
          <div class="bar-group">
            <span class="bar-label">{{ name }}</span>
            <div class="track"><div class="fill" :style="{ width: `${row.theirs}%` }" /></div>
          </div>
        </div>
      </li>
    </ul>

    <footer class="foot">
      <p class="foot-line">
        <span class="tag mint">가장 닮은 축</span>
        {{ closest.label }} · 차이 {{ closest.gap }}
      </p>
      <p class="foot-line">
        <span class="tag coral">가장 다른 축</span>
        {{ farthest.label }} · 차이 {{ farthest.gap }}
      </p>
      <p class="note">궁합은 대화 데이터로 계산한 추정이에요. 관계를 재는 점수가 아니에요.</p>
    </footer>
  </BaseModal>
</template>

<style scoped>
/* ── 궁합 점수 배너 ────────────────────────── */
.banner {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 20px;
  border-radius: 14px;
  /* 시안 Match Banner 의 연한 초록 */
  background: var(--dm-spring-green-77-30);
  /*
    마우스를 올리면 살짝 커지며 떠오른다 (5-3 · 5-1-b · 8-1 과 같은 값)
    모달 padding 이 24 라 1.5% 커져도(양옆 약 5px) 안쪽에서 끝나 스크롤이 생기지 않는다.
  */
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.banner:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-spring-green-77-35);
  box-shadow: var(--dm-shadow-lift);
}
.score-box {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.score {
  font-size: 40px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.unit {
  margin-left: 2px;
  font-size: 16px;
  font-weight: 500;
}
.grade {
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-spring-green-40);
}

.gauge-box {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
/* 시안 Track #dddddd + Fill #f2b84b → 브랜드 그라데이션으로 */
.gauge {
  height: 10px;
  border-radius: 999px;
  background: var(--dm-white-70);
  overflow: hidden;
}
.gauge-fill {
  height: 10px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.6s cubic-bezier(0.22, 1, 0.36, 1);
}
.banner-note {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-heading);
}

.section-title {
  margin-top: 4px;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── 축별 비교 ─────────────────────────────── */
.rows {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.row {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.row:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}
.top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  white-space: nowrap;
}
.row-label {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.vals {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.val {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.val.theirs {
  color: var(--dm-brand-purple);
  font-weight: 500;
}
.gap {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  transition:
    background 0.28s ease,
    color 0.28s ease;
}
/* 올린 줄의 차이 배지는 조금 더 진해진다 */
.row:hover .gap:not(.near) {
  background: var(--dm-surface-violet-18);
  color: var(--dm-brand-purple);
}
/* 차이가 작으면 초록으로 (잘 맞는 축) */
.gap.near {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}

.bars {
  display: flex;
  gap: 8px;
}
.bar-group {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.bar-label {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.track {
  height: 6px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
.fill {
  height: 6px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
/* 내 막대는 5-3 과 같은 규칙으로 연한 단색 */
.fill.mine {
  background: var(--dm-brand-violet);
  opacity: 0.7;
}

/* ── 발 ───────────────────────────────────── */
.foot {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.foot-line {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.tag {
  flex-shrink: 0;
  padding: 3px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
}
.tag.mint {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.tag.coral {
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}
.note {
  margin-top: 2px;
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

@media (prefers-reduced-motion: reduce) {
  .gauge-fill,
  .fill,
  .banner,
  .row,
  .gap {
    transition: none;
  }
  /* 움직임을 줄이는 설정이면 크기는 그대로 두고 색만 바뀐다 */
  .banner:hover,
  .row:hover {
    transform: none;
  }
}

@media (max-width: 560px) {
  .banner {
    flex-direction: column;
    align-items: flex-start;
  }
  .gauge-box {
    width: 100%;
  }
}
</style>
