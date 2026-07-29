<!--
  SpectrumDetailView = 대화 성향 스펙트럼 상세 ('/spectrum')
  Figma: 5-2. 대화 성향 스펙트럼 상세 (Relationship Prism) = 234:726

  ⚠️ 시안 값이 1.35배로 확대돼 있어 ÷1.35 한 값으로 옮겼다.
     (컬럼 972 → 720, 본문 907.2 → 672, 레이더 486 → 360, 점 9.45 → 7)

  육각형 꼭짓점에 마우스를 올리면
    · 그 점만 커지고 대표색(#6b4da6)이 된다
    · 레이더 안 축 이름과 아래 숫자·축 이름도 같이 대표색이 된다
    · 마우스를 떼면 모두 원래 색으로 돌아간다
  아래 숫자 카드에 올려도 같은 축이 강조된다. (같은 상태를 공유)

  관계 필터(종합/친구/연인…)를 누르면 점수가 바뀌는데,
  값을 바로 갈아끼우지 않고 0.65초 동안 부드럽게 이어서 움직인다.
  (숫자·육각형·유형 분포 막대가 함께 따라간다)
-->
<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import SpectrumRadar from '@/components/review/SpectrumRadar.vue'
import TypeAccordion from '@/components/spectrum/TypeAccordion.vue'
import iconChevron from '@/assets/icons/chevron-down.svg'

// 관계 필터 (종합이 기본)
const filters = [
  { key: 'all', label: '종합' },
  { key: 'friend', label: '친구' },
  { key: 'lover', label: '연인' },
  { key: 'family', label: '가족' },
  { key: 'coworker', label: '동료' },
  { key: 'etc', label: '기타' },
]
const activeFilter = ref('all')

// 순서가 레이더 꼭짓점 순서다 (12시부터 시계 방향)
const AXES = [
  { key: 'stability', label: '관계 안정성' },
  { key: 'energy', label: '성향 에너지' },
  { key: 'empathy', label: '공감 반응' },
  { key: 'speed', label: '답장 속도' },
  { key: 'participation', label: '대화 참여도' },
  { key: 'expression', label: '표현 풍부도' },
]

/*
  ⚠️ 관계별 점수는 모두 더미다. 시안에 정의된 건 '종합' 하나뿐이라
     나머지는 관계 특성이 드러나게 임시로 넣었다.
     (친구=참여·농담 높음 / 연인=공감·표현 높음 / 가족=안정성 높고 답장 느림 / 동료=답장 빠르고 표현 낮음)
     백엔드가 붙으면 SCORES 만 API 응답으로 바꾸면 된다.
*/
const SCORES = {
  all: [72, 64, 81, 43, 68, 75],
  friend: [78, 72, 84, 61, 80, 82],
  lover: [66, 81, 90, 74, 71, 88],
  family: [83, 52, 76, 35, 58, 61],
  coworker: [70, 47, 62, 88, 66, 54],
  etc: [61, 58, 70, 52, 60, 65],
}

const types = ['안정형', '공주형', '천사형', '거북이형', '진행자형', '다채형']

/*
  축마다 유형 3종. 마지막이 그 축이 기울어 있는 유형(near)이고 비중이 가장 크다.
  ⚠️ 관계 안정성만 시안에 있던 값이고, 나머지 5축은 임시 데이터다.
*/
const AXIS_TYPES = {
  stability: [
    { label: '회피형', desc: '갈등이나 감정 표현에서 거리를 두는 경향이 있어요.' },
    { label: '불안형', desc: '상대 반응과 관계 변화에 민감한 경향이 있어요.' },
    { label: '안정형', desc: '감정을 비교적 솔직하게 표현하고 대화를 이어가는 경향이 있어요.' },
  ],
  energy: [
    { label: '신중형', desc: '먼저 말을 꺼내기보다 상황을 지켜보는 편이에요.' },
    { label: '균형형', desc: '분위기에 맞춰 대화의 온도를 조절해요.' },
    { label: '공주형', desc: '대화에 에너지를 실어 분위기를 끌어올려요.' },
  ],
  empathy: [
    { label: '관찰형', desc: '바로 반응하기보다 상대의 말을 먼저 살펴요.' },
    { label: '담백형', desc: '감정보다 사실 중심으로 정리해 답해요.' },
    { label: '천사형', desc: '상대의 감정을 먼저 인정하고 오래 들어줘요.' },
  ],
  speed: [
    { label: '번개형', desc: '메시지를 받으면 거의 바로 답장해요.' },
    { label: '상황형', desc: '상황에 따라 답장 속도가 달라져요.' },
    { label: '거북이형', desc: '충분히 생각한 뒤 답장을 보내는 편이에요.' },
  ],
  participation: [
    { label: '청취형', desc: '주로 듣고 필요할 때만 말을 얹어요.' },
    { label: '동행형', desc: '상대의 흐름에 맞춰 함께 대화를 이어가요.' },
    { label: '진행자형', desc: '화제를 던지고 대화의 흐름을 주도해요.' },
  ],
  expression: [
    { label: '담담형', desc: '표현을 아끼고 간결하게 말해요.' },
    { label: '절제형', desc: '필요한 만큼만 감정을 드러내요.' },
    { label: '다채형', desc: '표현이 풍부해서 말맛이 살아 있어요.' },
  ],
}

/*
  점수에서 유형 분포를 만든다.
    상위 = round(점수 × 0.8), 남은 몫을 3:4 로 나눠 아래 두 유형에 배분.
  관계 안정성 72점 → 58 / 18 / 24 로 시안 값과 정확히 일치하고,
  관계를 바꾸면 분포도 함께 움직인다.
*/
function distribute(score) {
  const top = Math.round(score * 0.8)
  const rest = 100 - top
  const low = Math.round((rest * 3) / 7)
  return [low, rest - low, top]
}

// ── 관계 전환 애니메이션 ─────────────────────────
// 화면에 그려지는 점수 (소수점 포함 — 육각형이 부드럽게 움직이도록)
const shown = ref(SCORES.all.slice())
const TWEEN_MS = 650
const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
let frameId = null

// 가속 → 감속 (easeInOutCubic)
const ease = (t) => (t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2)

function selectFilter(key) {
  if (activeFilter.value === key) return
  activeFilter.value = key

  const target = SCORES[key]
  if (reduceMotion) {
    shown.value = target.slice()
    return
  }

  const from = shown.value.slice()
  const start = performance.now()
  if (frameId !== null) cancelAnimationFrame(frameId)

  const step = (now) => {
    const progress = Math.min((now - start) / TWEEN_MS, 1)
    const eased = ease(progress)
    shown.value = from.map((value, i) => value + (target[i] - value) * eased)
    frameId = progress < 1 ? requestAnimationFrame(step) : null
  }
  frameId = requestAnimationFrame(step)
}

onBeforeUnmount(() => {
  if (frameId !== null) cancelAnimationFrame(frameId)
})

// 레이더에 넘길 값 (애니메이션 중인 실수 점수)
const metrics = computed(() => AXES.map((axis, i) => ({ ...axis, score: shown.value[i] })))

// 유형 분포는 목표 점수 기준으로 만들고, 막대 폭에 CSS 트랜지션을 걸어 함께 움직인다
const detailItems = computed(() =>
  AXES.map((axis, i) => {
    const score = SCORES[activeFilter.value][i]
    const pcts = distribute(score)
    const rows = AXIS_TYPES[axis.key].map((type, j) => ({ ...type, pct: pcts[j] }))
    return {
      key: axis.key,
      label: axis.label,
      near: `${rows[rows.length - 1].label}에 가까워요`,
      rows,
    }
  }),
)

// 레이더와 숫자 목록이 함께 쓰는 강조 상태
const activeKey = ref(null)
function setActive(key) {
  activeKey.value = key
}

// "유형 설명 보기" 접기/펼치기
const detailOpen = ref(true)
</script>

<template>
  <div class="page">
    <div class="column">
      <header class="head">
        <h1 class="title">대화 성향 스펙트럼</h1>
        <p class="desc">대화 방식과 관계 속 반응을 간단하게 정리했어요.</p>
      </header>

      <div class="filters">
        <button
          v-for="filter in filters"
          :key="filter.key"
          type="button"
          class="filter"
          :class="{ active: activeFilter === filter.key }"
          @click="selectFilter(filter.key)"
        >
          {{ filter.label }}
        </button>
      </div>

      <SpectrumRadar
        :metrics="metrics"
        :active-key="activeKey"
        :width="672"
        :height="360"
        :center-y="165"
        :radius="130"
        :rings="[0.25, 0.5, 0.75, 1]"
        :dot-radius="3.5"
        :active-dot-radius="6"
        :label-size="11"
        show-labels
        @hover="setActive"
      />

      <!-- 축별 점수 — 레이더에서 강조한 축이 여기서도 대표색이 된다 -->
      <ul class="axis-values">
        <li
          v-for="metric in metrics"
          :key="metric.key"
          class="axis-val"
          :class="{ active: metric.key === activeKey }"
          @mouseenter="setActive(metric.key)"
          @mouseleave="setActive(null)"
        >
          <span class="score">{{ Math.round(metric.score) }}</span>
          <span class="axis-name">{{ metric.label }}</span>
        </li>
      </ul>

      <section class="type-section">
        <ul class="type-chips">
          <li v-for="type in types" :key="type" class="type-chip">{{ type }}</li>
        </ul>
        <p class="type-summary">
          이 데이터에서는 상대의 감정을 먼저 살피면서도 대화의 흐름은 적극적으로 이어가는 편이에요.
        </p>
      </section>

      <section class="detail-section">
        <button type="button" class="detail-toggle" @click="detailOpen = !detailOpen">
          <span>유형 설명 보기</span>
          <img :src="iconChevron" alt="" class="chevron" :class="{ up: detailOpen }" />
        </button>
        <TypeAccordion v-if="detailOpen" :items="detailItems" />
      </section>
    </div>
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

/* 시안 Column 972 ÷ 1.35 = 720 */
.column {
  display: flex;
  flex-direction: column;
  gap: 24px;
  width: min(720px, 100% - 48px);
  padding: 24px 0 48px;
}

.title {
  font-size: 25px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.desc {
  margin-top: 4px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.filter {
  padding: 8px 16px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 999px;
  background: var(--dm-surface-white-50);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.2s;
}
.filter:hover:not(.active) {
  color: var(--dm-brand-purple);
}
.filter.active {
  box-shadow: none;
  background: var(--dm-gradient-brand);
  color: #fff;
}

.axis-values {
  display: flex;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.axis-val {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  /* 강조 배경이 글자에 붙지 않도록 미리 여백을 준다 */
  margin: -6px -4px;
  padding: 6px 4px;
  border-radius: 8px;
  text-align: center;
  cursor: pointer;
  transition: background 0.2s;
}
.axis-val.active {
  background: var(--dm-surface-violet-16);
}

.score {
  font-size: 16px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  transition: color 0.2s;
}
.axis-name {
  font-size: 10px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  transition: color 0.2s;
}
/* 강조된 축은 숫자와 이름 모두 대표색으로 */
.axis-val.active .score,
.axis-val.active .axis-name {
  color: var(--dm-brand-purple);
}

.type-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.type-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.type-chip {
  padding: 6px 12px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 999px;
  background: var(--dm-surface-violet-18);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
}
.type-summary {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-heading);
}

.detail-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--dm-border-grey);
}
.detail-toggle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 0;
  border: none;
  background: transparent;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  cursor: pointer;
}
.chevron {
  display: block;
  width: 16px;
  height: 16px;
  transition: transform 0.2s;
}
.chevron.up {
  transform: rotate(180deg);
}

@media (max-width: 760px) {
  /* 좁은 화면에서는 축 점수를 두 줄로 흘린다 */
  .axis-values {
    flex-wrap: wrap;
  }
  .axis-val {
    flex: 0 0 30%;
  }
}
</style>
