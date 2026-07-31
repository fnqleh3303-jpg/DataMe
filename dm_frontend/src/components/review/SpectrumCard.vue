<!--
  SpectrumCard = 대화 성향 스펙트럼 (Figma 226:740)
  왼쪽 육각형 레이더 + 오른쪽 6가지 지표 바.

  레이더의 어떤 축에 마우스를 올리면 오른쪽 같은 지표가 강조되고,
  꼭짓점은 서비스 대표색으로 바뀐다.
  반대로 오른쪽 지표에 올려도 같은 축이 강조된다. (같은 상태를 공유)
-->
<script setup>
import { computed, ref } from 'vue'
import SpectrumRadar from '@/components/review/SpectrumRadar.vue'

const props = defineProps({
  // [{ key, label, score }] — 순서가 레이더 꼭짓점 순서(12시부터 시계방향)
  metrics: {
    type: Array,
    required: true,
  },
  // 카드 아래 요약 문구
  summary: {
    type: String,
    required: true,
  },
  // 대화 유형 목록 — { label, desc } 또는 문자열(설명 없이 이름만)
  types: {
    type: Array,
    required: true,
  },
  // 카드 맨 아래 작은 설명 (없으면 표시하지 않는다)
  foot: {
    type: String,
    default: '',
  },
  // 상세 화면 경로 (주면 제목 줄이 링크가 된다)
  to: {
    type: String,
    default: '',
  },
})

// 지금 보고 있는 축 (레이더 · 지표 목록이 함께 쓴다)
const activeKey = ref(null)

function setActive(key) {
  activeKey.value = key
}

// 문자열로 와도 { label, desc } 모양으로 맞추고,
// 랜딩 태그처럼 보라 → 민트 → 코랄 3색을 순서대로 돌려 입힌다
const tones = ['violet', 'mint', 'coral']
const typeItems = computed(() =>
  props.types.map((t, i) => ({
    ...(typeof t === 'string' ? { label: t, desc: '' } : t),
    tone: tones[i % tones.length],
  })),
)
</script>

<template>
  <section class="card">
    <!-- to 를 주면 제목 줄 전체가 상세 화면으로 가는 링크가 된다 -->
    <component :is="props.to ? 'RouterLink' : 'header'" :to="props.to || undefined" class="head">
      <span>대화 성향 스펙트럼</span>
      <span class="arrow">→</span>
    </component>

    <div class="box">
      <SpectrumRadar :metrics="props.metrics" :active-key="activeKey" @hover="setActive" />

      <ul class="metrics">
        <li
          v-for="metric in props.metrics"
          :key="metric.key"
          class="metric"
          :class="{ active: metric.key === activeKey }"
          @mouseenter="setActive(metric.key)"
          @mouseleave="setActive(null)"
        >
          <div class="lr">
            <span class="label">{{ metric.label }}</span>
            <span class="score">{{ metric.score }}</span>
          </div>
          <div class="track">
            <div class="fill" :style="{ width: `${metric.score}%` }" />
          </div>
        </li>
      </ul>
    </div>

    <!-- 스펙트럼 요약은 그래프 바로 아래에 붙인다 -->
    <p class="summary">{{ props.summary }}</p>

    <p class="type-label">나의 대화 유형</p>
    <!-- 테두리 박스 없이: 3색 파스텔 알약(랜딩 태그와 같은 말투) + 아래 설명 -->
    <ul class="types">
      <li v-for="type in typeItems" :key="type.label" class="type-item">
        <span class="type-chip" :class="type.tone">{{ type.label }}</span>
        <p v-if="type.desc" class="type-desc">{{ type.desc }}</p>
      </li>
    </ul>

    <p v-if="props.foot" class="foot">{{ props.foot }}</p>
  </section>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
}

.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.arrow {
  color: var(--dm-text-muted);
}

.box {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 20px;
  border-radius: 16px;
  background: var(--dm-surface-violet-8);
}

.metrics {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.metric {
  display: flex;
  flex-direction: column;
  gap: 6px;
  /* 강조될 때 배경이 글자에 붙지 않도록 미리 여백을 준다 */
  margin: -6px -8px;
  padding: 6px 8px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}
.metric.active {
  background: var(--dm-surface-violet-16);
}

.lr {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  white-space: nowrap;
}
.label {
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  transition: color 0.2s;
}
.metric.active .label {
  color: var(--dm-brand-purple);
  font-weight: 700;
}
.score {
  font-size: 13px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.track {
  height: 8px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
.fill {
  height: 8px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  /* 관계를 바꿀 때 막대가 부드럽게 자란다 */
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}

@media (prefers-reduced-motion: reduce) {
  .fill {
    transition: none;
  }
}

.type-label {
  margin-top: 8px;
  font-size: 10px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 유형: 테두리 박스 없이 3색 파스텔 알약 + 설명, 여백으로만 나눈다 */
.types {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px 24px;
  margin: 2px 0 0;
  padding: 0;
  list-style: none;
}
.type-item {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

/* 랜딩의 말투 태그와 같은 3색 알약 (보더 없이 파스텔 배경만) */
.type-chip {
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  transition:
    background 0.2s,
    transform 0.2s;
}
.type-chip.violet {
  background: var(--dm-blue-81-22);
  color: var(--dm-blue-63);
}
.type-chip.mint {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.type-chip.coral {
  background: var(--dm-red-82-25);
  color: var(--dm-red-62);
}
/* 마우스를 올리면 살짝 떠오르며 색이 진해진다 */
.type-item:hover .type-chip {
  transform: translateY(-1px);
}
.type-item:hover .type-chip.violet {
  background: rgba(185, 167, 245, 0.4);
}
.type-item:hover .type-chip.mint {
  background: rgba(159, 232, 210, 0.5);
}
.type-item:hover .type-chip.coral {
  background: rgba(255, 180, 163, 0.45);
}

.type-desc {
  padding-left: 2px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--dm-text-muted);
}

@media (max-width: 640px) {
  .types {
    grid-template-columns: 1fr;
  }
}

.summary {
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.foot {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

@media (max-width: 860px) {
  /* 좁은 화면에서는 레이더를 위로 올린다 */
  .box {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
