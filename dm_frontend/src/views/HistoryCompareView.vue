<!--
  HistoryCompareView = 이전 기록 비교 ('/history')
  Figma: 5-1-b. 이전 기록 비교 (Relationship Prism) = 533:3442

  ⚠️ 이 화면만 시안 값을 읽지 못하고 만들었다.
     작업 시점에 Figma MCP 가 호출 한도(Starter plan)에 걸려 노드를 열 수 없었다.
     그래서 폭·간격·색은 같은 계열 화면(5-3 친구인 나 상세, 5-4 말습관 상세)의
     규칙을 그대로 따랐다. (Column 600px = 시안 810 ÷ 1.35, 카드 padding 16)
     한도가 풀리면 533:3442 를 열어 수치와 문구를 맞춰야 한다.

  들어오는 길: 내 프로필(5-1) 헤더의 "이전 기록 비교하기" 버튼
  나가는 길:  왼쪽 위 화살표 → 다시 5-1 프로필

  기간을 바꾸면 점수와 막대가 툭 바뀌지 않고 부드럽게 이어진다.
  (막대는 CSS transition, 숫자는 requestAnimationFrame 으로 보간)
-->
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import RelationTabs from '@/components/profile/RelationTabs.vue'

// ── 기간 (⚠️ 더미) ────────────────────────────────
const periods = [
  { key: '3m', label: '3개월 전' },
  { key: '6m', label: '6개월 전' },
  { key: '1y', label: '1년 전' },
]
const activePeriod = ref('3m')

// 지금 기록
const now = {
  date: '2026.07.20',
  completion: 68,
  messages: '12,480',
  role: '조용한 분위기 메이커',
}

// 비교 대상 기록 (⚠️ 값·문구 모두 더미)
const snapshots = {
  '3m': {
    date: '2026.04.20',
    completion: 52,
    messages: '8,140',
    role: '말 아끼는 관찰자',
    scores: {
      stability: 63,
      energy: 66,
      empathy: 72,
      speed: 47,
      participation: 61,
      expression: 70,
    },
  },
  '6m': {
    date: '2026.01.18',
    completion: 41,
    messages: '5,220',
    role: '조심스러운 청취자',
    scores: {
      stability: 55,
      energy: 61,
      empathy: 64,
      speed: 52,
      participation: 58,
      expression: 61,
    },
  },
  '1y': {
    date: '2025.07.22',
    completion: 28,
    messages: '2,470',
    role: '짧게 답하는 사람',
    scores: {
      stability: 48,
      energy: 58,
      empathy: 55,
      speed: 58,
      participation: 50,
      expression: 52,
    },
  },
}

// 순서는 스펙트럼 육각형 꼭짓점 순서와 같게 뒀다 (화면끼리 눈이 익도록)
const metricDefs = [
  {
    key: 'stability',
    label: '관계 안정성',
    now: 72,
    up: '대화가 끊기는 구간이 줄었어요.',
    down: '연락 간격이 조금 벌어졌어요.',
  },
  {
    key: 'energy',
    label: '성향 에너지',
    now: 64,
    up: '먼저 말을 꺼내는 일이 늘었어요.',
    down: '예전보다 차분하게 대화해요.',
  },
  {
    key: 'empathy',
    label: '공감 반응',
    now: 81,
    up: '상대 말에 반응하는 표현이 늘었어요.',
    down: '맞장구보다 정보 전달이 늘었어요.',
  },
  {
    key: 'speed',
    label: '답장 속도',
    now: 43,
    up: '답장까지 걸리는 시간이 짧아졌어요.',
    down: '답장을 모아서 보내는 편이 됐어요.',
  },
  {
    key: 'participation',
    label: '대화 참여도',
    now: 68,
    up: '대화에서 차지하는 몫이 늘었어요.',
    down: '듣는 쪽에 조금 더 가까워졌어요.',
  },
  {
    key: 'expression',
    label: '표현 풍부도',
    now: 75,
    up: '이모티콘·사진 사용이 늘었어요.',
    down: '표현이 담백해졌어요.',
  },
]

const past = computed(() => snapshots[activePeriod.value])

/*
  기간을 바꾸면 이전 점수가 목표값까지 부드럽게 흐른다.
  (막대 폭은 CSS 가 맡고, 숫자는 CSS 로 보간할 수 없어 직접 굴린다)
*/
const TWEEN_MS = 650
const shown = ref({ ...snapshots['3m'].scores })
let frame = null
const reduceMotion =
  typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

watch(activePeriod, (key) => {
  const to = snapshots[key].scores
  if (reduceMotion) {
    shown.value = { ...to }
    return
  }
  const from = { ...shown.value }
  const start = performance.now()
  cancelAnimationFrame(frame)
  const step = (stamp) => {
    const t = Math.min((stamp - start) / TWEEN_MS, 1)
    // easeInOutCubic — 5-2 스펙트럼 화면과 같은 곡선
    const e = t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2
    const next = {}
    for (const metricKey in to)
      next[metricKey] = from[metricKey] + (to[metricKey] - from[metricKey]) * e
    shown.value = next
    if (t < 1) frame = requestAnimationFrame(step)
  }
  frame = requestAnimationFrame(step)
})

onBeforeUnmount(() => cancelAnimationFrame(frame))

const metrics = computed(() =>
  metricDefs.map((metric) => {
    const before = shown.value[metric.key]
    const delta = metric.now - Math.round(before)
    return {
      ...metric,
      before: Math.round(before),
      beforeRatio: before,
      delta,
      note: delta === 0 ? '거의 그대로예요.' : delta > 0 ? metric.up : metric.down,
    }
  }),
)

// 가장 많이 변한 지표 — 요약 문장에 쓴다 (목록 순서는 그대로 둬서 눈이 흔들리지 않게)
const biggest = computed(() =>
  metrics.value.reduce((top, metric) =>
    Math.abs(metric.delta) > Math.abs(top.delta) ? metric : top,
  ),
)
const risen = computed(() => metrics.value.filter((metric) => metric.delta > 0).length)

const periodLabel = computed(() => periods.find((p) => p.key === activePeriod.value).label)
</script>

<template>
  <div class="page">
    <div class="column">
      <header class="topbar">
        <!-- 화살표 → 내 프로필(5-1) 로 돌아간다 -->
        <RouterLink to="/profile" class="back" aria-label="내 프로필로 돌아가기" title="내 프로필">
          <svg width="18.4" height="18.4" viewBox="0 0 18.4 18.4" fill="none" aria-hidden="true">
            <path d="M11.5 4.6 L6.9 9.2 L11.5 13.8" stroke="currentColor" stroke-width="1.53333" />
          </svg>
        </RouterLink>
        <div class="titles">
          <h1 class="title">이전 기록 비교</h1>
          <p class="subtitle">{{ past.date }} 기록과 {{ now.date }} 기록을 나란히 놓고 봤어요</p>
        </div>
      </header>

      <RelationTabs v-model="activePeriod" :tabs="periods" />

      <section class="summary">
        <!-- "전와" 처럼 조사가 어긋나지 않게 "기록과" 를 끼워 넣었다 -->
        <p class="summary-label">{{ periodLabel }} 기록과 비교하면</p>
        <p class="summary-head">
          <span class="summary-line">{{ biggest.label }}이(가)</span>
          <span class="summary-line">
            {{
              biggest.delta >= 0 ? `${biggest.delta}점 올랐어요` : `${-biggest.delta}점 내려갔어요`
            }}
          </span>
        </p>
        <p class="summary-foot">
          6가지 축 가운데 {{ risen }}개가 올랐어요 · 완성도 {{ past.completion }}% →
          {{ now.completion }}%
        </p>
      </section>

      <h2 class="section-title">지표별 변화</h2>

      <ul class="cards">
        <li v-for="metric in metrics" :key="metric.key" class="card">
          <div class="top">
            <span class="card-label">{{ metric.label }}</span>
            <span class="vals">
              <span class="val">{{ metric.before }}</span>
              <span class="arrow">→</span>
              <!--
                지금 점수는 마우스를 올릴 때만 강조된다.
                굵기는 CSS 로 보간되지 않으므로 일반/굵은 두 겹을 겹쳐 두고
                투명도를 교차시킨다 — 칸 폭이 굵은 쪽에 맞춰져 밀림이 없다. (5-3 과 같은 방식)
              -->
              <span class="val current">
                <span class="plain">{{ metric.now }}</span>
                <span class="strong" aria-hidden="true">{{ metric.now }}</span>
              </span>
              <span
                class="badge"
                :class="metric.delta > 0 ? 'up' : metric.delta < 0 ? 'down' : 'flat'"
              >
                {{
                  metric.delta > 0 ? `+${metric.delta}` : metric.delta === 0 ? '±0' : metric.delta
                }}
              </span>
            </span>
          </div>

          <div class="bars">
            <div class="bar-group">
              <span class="bar-label">{{ past.date }}</span>
              <div class="track">
                <div class="fill before" :style="{ width: `${metric.beforeRatio}%` }" />
              </div>
            </div>
            <div class="bar-group">
              <span class="bar-label">{{ now.date }}</span>
              <div class="track">
                <div class="fill after" :style="{ width: `${metric.now}%` }" />
              </div>
            </div>
          </div>

          <p class="note">{{ metric.note }}</p>
        </li>
      </ul>

      <h2 class="section-title">역할 변화</h2>

      <section class="card role">
        <div class="role-row">
          <span class="role-side">
            <span class="role-when">{{ past.date }}</span>
            <span class="role-name">{{ past.role }}</span>
          </span>
          <span class="arrow big">→</span>
          <span class="role-side right">
            <span class="role-when">{{ now.date }}</span>
            <span class="role-name accent">{{ now.role }}</span>
          </span>
        </div>
        <p class="note">
          분석한 대화가 {{ past.messages }}개에서 {{ now.messages }}개로 늘면서 역할 설명도 함께
          바뀌었어요.
        </p>
      </section>

      <h2 class="section-title">기록 목록</h2>

      <!-- 각 줄의 화살표(줄 전체가 링크) → 5-1 프로필 -->
      <ul class="cards">
        <li>
          <RouterLink
            to="/profile"
            class="card record now"
            :aria-label="`${now.date} 기록 프로필 보기`"
          >
            <span class="record-date">{{ now.date }}</span>
            <span class="record-meta">지금 기록 · 대화 {{ now.messages }}개</span>
            <span class="record-completion">완성도 {{ now.completion }}%</span>
            <svg
              class="record-arrow"
              width="18.4"
              height="18.4"
              viewBox="0 0 18.4 18.4"
              fill="none"
              aria-hidden="true"
            >
              <path d="M6.9 4.6 L11.5 9.2 L6.9 13.8" stroke="currentColor" stroke-width="1.53333" />
            </svg>
          </RouterLink>
        </li>
        <li v-for="period in periods" :key="period.key">
          <RouterLink
            to="/profile"
            class="card record"
            :aria-label="`${snapshots[period.key].date} 기록 프로필 보기`"
          >
            <span class="record-date">{{ snapshots[period.key].date }}</span>
            <span class="record-meta">
              {{ period.label }} · 대화 {{ snapshots[period.key].messages }}개
            </span>
            <span class="record-completion">완성도 {{ snapshots[period.key].completion }}%</span>
            <svg
              class="record-arrow"
              width="18.4"
              height="18.4"
              viewBox="0 0 18.4 18.4"
              fill="none"
              aria-hidden="true"
            >
              <path d="M6.9 4.6 L11.5 9.2 L6.9 13.8" stroke="currentColor" stroke-width="1.53333" />
            </svg>
          </RouterLink>
        </li>
      </ul>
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

/* 5-3 · 5-4 와 같은 격자 (시안 Column 810 ÷ 1.35 = 600) */
.column {
  width: min(600px, 100% - 48px);
  padding: 24px 0 48px;
}

.topbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 24px;
}

/* 뒤로 가는 화살표 — 내 프로필(5-1) 로 */
.back {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 10px;
  background: var(--dm-surface-white-60);
  color: var(--dm-text-muted);
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.24s ease,
    color 0.24s ease,
    box-shadow 0.24s ease;
}
.back:hover {
  transform: scale(1.06);
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}
.back:active {
  transform: scale(0.98);
}

.titles {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.title {
  font-size: 25px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.subtitle {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.tabs {
  margin-top: 20px;
}

.summary {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 24px;
  padding: 24px;
  border-radius: 16px;
  background: var(--dm-gradient-discovery);
}
.summary-label {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: #fff;
}
.summary-head {
  display: flex;
  flex-direction: column;
  font-size: 20px;
  font-weight: 700;
  color: var(--dm-text-on-brand-faint);
}
.summary-line {
  line-height: 28px;
}
.summary-foot {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-on-brand-sub);
}

.section-title {
  margin-top: 24px;
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.cards {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

/* 마우스를 올리면 살짝 커지며 떠오른다 (transform 이라 옆 카드 배치는 그대로) */
.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 12px;
  background: var(--dm-surface-white-65);
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.card:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}
.card.role {
  margin-top: 16px;
}

.top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  white-space: nowrap;
}
.card-label {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.vals {
  display: flex;
  align-items: center;
  gap: 8px;
}
.val,
.arrow {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
/* 지금 점수는 카드에 마우스를 올릴 때만 강조된다 (5-3 과 같은 겹치기 방식) */
.val.current {
  display: grid;
  justify-items: end;
}
.val.current > span {
  grid-area: 1 / 1;
  transition: opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}
.val.current .plain {
  opacity: 1;
}
.val.current .strong {
  opacity: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--dm-brand-purple);
}
.card:hover .val.current .plain {
  opacity: 0;
}
.card:hover .val.current .strong {
  opacity: 1;
}

.badge {
  padding: 3px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
}
.badge.up {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.badge.down {
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}
.badge.flat {
  background: var(--dm-surface-violet-15);
  color: var(--dm-text-muted);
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
  /* 기간을 바꿀 때 막대가 부드럽게 자란다 */
  transition: width 0.65s cubic-bezier(0.4, 0, 0.2, 1);
}
/* 이전 기록은 연한 단색, 지금 기록은 브랜드 그라데이션 (5-3 과 같은 규칙) */
.fill.before {
  background: var(--dm-brand-violet);
  opacity: 0.7;
}
.fill.after {
  background: var(--dm-gradient-brand);
}

.note {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── 역할 변화 ─────────────────────────────── */
.role-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.role-side {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.role-side.right {
  align-items: flex-end;
  text-align: right;
}
.role-when {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.role-name {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.role-name.accent {
  font-weight: 700;
  color: var(--dm-brand-purple);
}
.arrow.big {
  flex-shrink: 0;
  font-size: 16px;
}

/* ── 기록 목록 ─────────────────────────────── */
.card.record {
  flex-direction: row;
  align-items: center;
  gap: 12px;
  white-space: nowrap;
}
.record-date {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.record-meta {
  flex: 1;
  min-width: 0;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
}
.record-completion {
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
}
/* 줄에 마우스를 올리면 화살표가 진해지며 살짝 오른쪽으로 밀린다 */
.record-arrow {
  flex-shrink: 0;
  color: var(--dm-text-muted);
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    color 0.28s ease;
}
.card.record:hover .record-arrow {
  transform: translateX(3px);
  color: var(--dm-brand-purple);
}
/* 지금 기록만 배경을 살짝 진하게 */
.card.record.now {
  background: var(--dm-surface-violet-14);
}
.card.record.now:hover {
  background: var(--dm-surface-violet-18);
}

/* 움직임을 줄이는 설정이면 크기 변화 없이 색만 바뀐다 */
@media (prefers-reduced-motion: reduce) {
  .card,
  .back,
  .fill,
  .record-arrow,
  .val.current > span {
    transition: none;
  }
  .card:hover,
  .back:hover,
  .card.record:hover .record-arrow {
    transform: none;
  }
}

@media (max-width: 520px) {
  .top {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
