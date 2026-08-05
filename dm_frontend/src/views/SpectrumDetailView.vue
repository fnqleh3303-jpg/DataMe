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

  관계는 이 화면에서 바꾸지 않는다 — 내 프로필(/profile)에서 고른 관계가
  ?relation= 쿼리로 넘어오고, 여기서는 그 관계 기준으로만 보여준다.
  (예전에는 여기에도 관계 필터가 있었는데 프로필과 중복이라 뺐다)
-->
<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import SpectrumRadar from '@/components/review/SpectrumRadar.vue'
import { RELATION_LABELS, fetchSpectrum, resolveRelationId } from '@/api/profile'

// 프로필에서 고른 관계 (?relation=friend) — 없거나 이상하면 종합
const route = useRoute()
const relation = RELATION_LABELS[route.query.relation] ? String(route.query.relation) : 'all'
const relationLabel = RELATION_LABELS[relation]

// 순서가 레이더 꼭짓점 순서다 (12시부터 시계 방향)
const AXES = [
  { key: 'stability', code: 'STABLE_RELATIONSHIP', label: '관계 안정성' },
  { key: 'energy', code: 'PREFERENCE_ENERGY', label: '성향 에너지' },
  { key: 'empathy', code: 'REACTION', label: '공감 반응' },
  { key: 'speed', code: 'REPLY_SPEED', label: '답장 속도' },
  { key: 'participation', code: 'PARTICIPATION_RATE', label: '대화 참여도' },
  { key: 'expression', code: 'EXPRESSION', label: '표현 풍부도' },
]

/*
  점수는 GET /profiles/me/relations/{id}/spectrum 에서 받아온다.
  아직 분석 전이면 404 라 null 이 오고, 화면은 안내 문구를 보여준다.
*/
const spectrum = ref(null)
const loading = ref(true)
const loadError = ref('')

onMounted(async () => {
  try {
    const relationId = await resolveRelationId(relation)
    if (relationId) spectrum.value = await fetchSpectrum(relationId)
  } catch (error) {
    loadError.value = error?.message ?? '스펙트럼을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
})

// 지표코드 → 점수. 아직 없으면 0 으로 둔다 (레이더가 찌그러지지 않게)
const scoreByCode = computed(() =>
  Object.fromEntries((spectrum.value?.metrics ?? []).map((m) => [m.code, m.score])),
)
const hasProfile = computed(() => (spectrum.value?.metrics?.length ?? 0) > 0)

const AXIS_PAIRS = {
  stability: { left: '불안형', right: '안정형', scoreSide: 'right', color: 'var(--dm-rainbow-5)' },
  energy: { left: '공주', right: '장군', scoreSide: 'right', color: 'var(--dm-rainbow-3)' },
  empathy: { left: '악마', right: '천사', scoreSide: 'right', color: 'var(--dm-rainbow-4)' },
  speed: { left: '거북이', right: '토끼', scoreSide: 'right', color: 'var(--dm-rainbow-2)' },
  participation: {
    left: '청중형',
    right: '진행자형',
    scoreSide: 'right',
    color: 'var(--dm-rainbow-7)',
  },
  expression: { left: '과묵형', right: '풍부형', scoreSide: 'right', color: 'var(--dm-rainbow-1)' },
}

/*
  화면에 그려지는 점수 — 관계는 프로필에서 정해져 들어오므로
  이 화면 안에서 바뀌지 않는다. (예전의 필터 전환 트윈은 필터와 함께 뺐다)
*/
const metrics = computed(() =>
  AXES.map((axis) => ({ ...axis, score: scoreByCode.value[axis.code] ?? 0 })),
)

/*
  성향 검사식 양쪽 % 목록.
  왼쪽 % + 오른쪽 % = 100 이고, 큰 쪽이 진하게 강조된다.
  막대는 강한 쪽 끝에서부터 그 비중만큼 색이 칠해진다.
*/
const pairItems = computed(() =>
  AXES.map((axis) => {
    const pair = AXIS_PAIRS[axis.key]
    const score = Math.round(scoreByCode.value[axis.code] ?? 0)
    const leftPct = pair.scoreSide === 'left' ? score : 100 - score
    const rightPct = 100 - leftPct
    const dominant = leftPct >= rightPct ? 'left' : 'right'
    return {
      key: axis.key,
      title: axis.label,
      color: pair.color,
      left: { label: pair.left, pct: leftPct },
      right: { label: pair.right, pct: rightPct },
      dominant,
      fillPct: Math.max(leftPct, rightPct),
    }
  }),
)

// 위 칩 목록 — 축마다 강한 쪽 유형 이름을 모아 보여준다
const types = computed(() => pairItems.value.map((item) => item[item.dominant].label))

// 레이더와 숫자 목록이 함께 쓰는 강조 상태
const activeKey = ref(null)
function setActive(key) {
  activeKey.value = key
}
</script>

<template>
  <div class="page">
    <div class="column">
      <header class="head">
        <div class="title-row">
          <h1 class="title">대화 성향 스펙트럼</h1>
          <!-- 프로필에서 고른 관계 표시 (여기서는 바꿀 수 없다) -->
          <span class="relation-pill">{{ relationLabel }}</span>
        </div>
        <p class="desc">대화 방식과 관계 속 반응을 간단하게 정리했어요.</p>
      </header>

      <p v-if="loadError" class="notice">{{ loadError }}</p>
      <p v-else-if="loading" class="notice">불러오는 중이에요…</p>
      <p v-else-if="!hasProfile" class="notice">
        이 관계의 분석 결과가 아직 없어요. 메인 화면에서 대화를 업로드하면 분석이 시작돼요.
      </p>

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

      <!-- 성향 검사식 양쪽 유형 % (접는 아코디언 대신 항상 펼쳐 보여준다) -->
      <section class="pair-card">
        <div v-for="item in pairItems" :key="item.key" class="pair">
          <p class="pair-title">{{ item.title }}</p>

          <div class="pair-row">
            <span
              class="pair-pct"
              :class="{ strong: item.dominant === 'left' }"
              :style="item.dominant === 'left' ? { color: item.color } : undefined"
            >
              {{ item.left.pct }}%
            </span>
            <div class="pair-track">
              <div
                class="pair-fill"
                :style="{
                  width: `${item.fillPct}%`,
                  background: item.color,
                  [item.dominant === 'left' ? 'left' : 'right']: 0,
                }"
              />
            </div>
            <span
              class="pair-pct"
              :class="{ strong: item.dominant === 'right' }"
              :style="item.dominant === 'right' ? { color: item.color } : undefined"
            >
              {{ item.right.pct }}%
            </span>
          </div>

          <div class="pair-labels">
            <span
              class="pair-label"
              :class="{ strong: item.dominant === 'left' }"
              :style="item.dominant === 'left' ? { color: item.color } : undefined"
            >
              {{ item.left.label }}
            </span>
            <span
              class="pair-label"
              :class="{ strong: item.dominant === 'right' }"
              :style="item.dominant === 'right' ? { color: item.color } : undefined"
            >
              {{ item.right.label }}
            </span>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
/* 분석 전 · 로딩 · 오류 안내 */
.notice {
  margin: 16px 0;
  padding: 14px 16px;
  border-radius: 12px;
  background: rgba(0, 0, 0, 0.04);
  font-size: 14px;
  line-height: 1.5;
  color: #555;
  text-align: center;
}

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

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
/* 지금 어떤 관계 기준인지 알려주는 표시 (버튼 아님) */
.relation-pill {
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: #fff;
  white-space: nowrap;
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

/* ── 성향 검사식 양쪽 유형 % 카드 ────────────────── */
.pair-card {
  display: flex;
  flex-direction: column;
  gap: 28px;
  padding: 28px 32px;
  border-radius: 16px;
  background: var(--dm-surface-white-65);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
}

.pair {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.pair-title {
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
}

.pair-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.pair-pct {
  flex-shrink: 0;
  min-width: 42px;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.pair-pct:last-child {
  text-align: right;
}
.pair-pct.strong {
  font-weight: 700;
}

/* 막대 — 강한 쪽 끝에서부터 그 비중만큼 칠해진다 */
.pair-track {
  position: relative;
  flex: 1;
  min-width: 0;
  height: 10px;
  border-radius: 999px;
  background: var(--dm-surface-violet-8);
  overflow: hidden;
}
.pair-fill {
  position: absolute;
  top: 0;
  height: 100%;
  border-radius: 999px;
  /* 관계가 바뀌면 막대가 부드럽게 자란다 */
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}

.pair-labels {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 54px; /* % 숫자 폭 + 간격만큼 안쪽으로 — 라벨이 막대 양끝과 맞는다 */
}
.pair-label {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.pair-label.strong {
  font-weight: 700;
}

@media (max-width: 560px) {
  .pair-card {
    padding: 20px;
  }
  .pair-labels {
    padding: 0 54px;
  }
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
