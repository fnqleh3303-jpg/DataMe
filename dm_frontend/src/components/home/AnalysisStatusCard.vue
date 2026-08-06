<!--
  AnalysisStatusCard = 홈 본문 맨 위 "분석 현황" 카드
  시안: design_handoff_home_layout (핵심 변경 2번)

  세 가지 상태를 한 자리에서 보여준다.
    1. 진행 중        → 진행률 게이지 + 남은 시간 어림
    2. 갓 끝났을 때   → "결과 보기" / "무엇이 바뀌었나요?" (하루 동안)
    3. 그 밖(하루 지났거나 이력이 없을 때)
                      → "대화 올리기" 버튼

  업로드 폼은 이 카드 안이 아니라 홈 맨 아래 접힌 구역에 있다.
  버튼을 누르면 그 구역이 펼쳐지며 화면이 그 자리로 내려간다.
  (시안은 카드 안에 합치는 안이었는데, 폼이 본문 흐름을 끊어 되돌렸다)

  진행률·완료 시각·방금 분석한 관계는 알림 스토어가 들고 있다 (헤더 드롭다운과 같은 값).
  "결과 보기" 는 방금 분석한 관계의 내 프로필로 간다.
-->
<script setup>
import { computed } from 'vue'
import { KEY_BY_TYPE, RELATION_LABELS } from '@/api/profile'
import { useNotificationStore } from '@/stores/notifications'

const emit = defineEmits(['upload'])
const store = useNotificationStore()

// 갓 끝난 것으로 볼 시간 — 하루
const FRESH_MS = 24 * 60 * 60 * 1000

const running = computed(() => store.analysis.running)
const progress = computed(() => Math.round(store.analysis.progress))

// 완료 후 하루가 안 지났으면 결과를 보라고 안내한다
const justFinished = computed(() => {
  const at = store.analysisFinishedAt
  return !running.value && !!at && Date.now() - at < FRESH_MS
})

/*
  남은 시간 어림 — 서버가 알려주지 않아 진행률로 대충 환산한다.
  전체를 5분으로 보고 남은 비율만큼 계산한다. (0분이 나오지 않게 최소 1분)
*/
const TOTAL_MIN = 5
const remainText = computed(() => {
  const left = Math.ceil(((100 - progress.value) / 100) * TOTAL_MIN)
  return `약 ${Math.max(1, left)}분 남음`
})

/*
  결과 보기 — 방금 분석한 관계의 내 프로필로 간다.
  관계를 알면 버튼에 관계 이름을 넣어 어디로 가는지 미리 알려준다.
*/
const resultTo = computed(() => store.analysisResultTo)
const resultRelation = computed(() => KEY_BY_TYPE[store.analysisRelationType] ?? 'all')
const resultLabel = computed(() =>
  resultRelation.value === 'all'
    ? '결과 보기'
    : `${RELATION_LABELS[resultRelation.value]} 프로필 보기`,
)

// 완료가 며칠 전인지 (3번 상태의 부제)
const sinceText = computed(() => {
  const at = store.analysisFinishedAt
  if (!at) return '아직 올린 대화가 없어요'
  const days = Math.floor((Date.now() - at) / FRESH_MS)
  if (days <= 0) return ''
  if (days === 1) return '어제 분석했어요'
  if (days < 7) return `${days}일 전에 분석했어요`
  return '분석한 지 한참 됐어요'
})
</script>

<template>
  <section class="card">
    <!-- 시안 장식 — 우상단 보라 블롭 (카드 밖으로 넘치지 않게 overflow hidden) -->
    <span class="blob" aria-hidden="true" />

    <p class="kicker">분석 현황</p>

    <!-- ── 1. 진행 중 ─────────────────────────── -->
    <template v-if="running">
      <div class="head-row">
        <span class="dot running" aria-hidden="true" />
        <p class="head">대화를 분석하고 있어요</p>
        <span class="percent">{{ progress }}%</span>
      </div>

      <div class="gauge">
        <div class="gauge-fill" :style="{ width: `${progress}%` }" />
      </div>

      <p class="note">{{ remainText }} · 다른 화면을 봐도 계속 진행돼요</p>
    </template>

    <!-- ── 2. 갓 끝났을 때 (하루 동안) ─────────── -->
    <template v-else-if="justFinished">
      <div class="head-row">
        <span class="dot done" aria-hidden="true" />
        <p class="head">분석이 끝났어요</p>
        <span class="badge">새 결과</span>
      </div>

      <p class="note">새로 만들어진 프로필을 확인해 보세요.</p>

      <div class="cta-row">
        <RouterLink :to="resultTo" class="btn primary">{{ resultLabel }}</RouterLink>
        <RouterLink to="/history" class="btn ghost">무엇이 바뀌었나요?</RouterLink>
      </div>
    </template>

    <!-- ── 3. 하루 지났거나 아직 분석한 적 없을 때 ── -->
    <template v-else>
      <div class="head-row">
        <span class="dot idle" aria-hidden="true" />
        <p class="head">새 대화로 프로필을 갱신해 보세요</p>
      </div>

      <p class="note">
        {{ sinceText ? `${sinceText} · ` : '' }}최근 대화를 올리면 달라진 내 모습이 보여요
      </p>

      <!--
        누르면 맨 아래 "대화 올리기" 구역이 펼쳐지며 그 자리로 내려간다.
        (개인정보 문구는 그 구역에 있으므로 여기서 또 쓰지 않는다)
      -->
      <div class="cta-row">
        <button type="button" class="btn primary" @click="emit('upload')">대화 올리기</button>
      </div>
    </template>
  </section>
</template>

<style scoped>
/* HomeCard 본문 카드와 같은 값 */
.card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 24px 26px;
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 20px;
  backdrop-filter: blur(14px);
  overflow: hidden;
}

/* 우상단 보라 블롭 (시안 220px) */
.blob {
  position: absolute;
  top: -90px;
  right: -60px;
  width: 220px;
  height: 220px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(184, 166, 232, 0.22), transparent 70%);
  pointer-events: none;
}

.kicker {
  position: relative;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
}

.head-row {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
}
/* 시안 19px/700 */
.head {
  flex: 1;
  min-width: 0;
  font-size: 19px;
  font-weight: 700;
  letter-spacing: -0.01em;
  line-height: 1.35;
  color: var(--dm-violet-18);
  word-break: keep-all;
}
.percent {
  flex-shrink: 0;
  font-size: 15px;
  font-weight: 800;
  line-height: var(--dm-lh-tight);
  color: var(--dm-blue-63);
}

/* 상태 점 — 시안 9px. 진행 중일 때만 숨을 쉰다 */
.dot {
  width: 9px;
  height: 9px;
  flex-shrink: 0;
  border-radius: 50%;
}
.dot.running {
  background: var(--dm-blue-63);
  animation: breathe 1.6s ease-in-out infinite;
}
.dot.done {
  background: var(--dm-spring-green-40);
}
.dot.idle {
  background: var(--dm-border-violet-45);
}
@keyframes breathe {
  0%,
  100% {
    opacity: 0.3;
  }
  50% {
    opacity: 1;
  }
}

.badge {
  flex-shrink: 0;
  padding: 3px 10px;
  border-radius: var(--dm-radius-pill);
  background: var(--dm-spring-green-77-30);
  font-size: 11px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-spring-green-40);
}

.gauge {
  position: relative;
  height: 7px;
  border-radius: 999px;
  background: var(--dm-white-70);
  overflow: hidden;
}
.gauge-fill {
  height: 7px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}

.note {
  position: relative;
  font-size: 13.5px;
  line-height: 1.6;
  color: var(--dm-text-muted);
  word-break: keep-all;
}

/* CTA + 개인정보 캡션 한 줄 */
.cta-row {
  position: relative;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-top: 2px;
}
.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: var(--dm-radius-pill);
  font-family: inherit;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  cursor: pointer;
  transition:
    filter 0.2s,
    background 0.2s,
    color 0.2s;
}
/* 시안: 11px 26px · 14px/700 */
.btn.primary {
  padding: 11px 26px;
  background: var(--dm-gradient-brand);
  font-size: 14px;
  font-weight: 700;
  color: #fff;
}
.btn.primary:hover {
  filter: brightness(1.06);
}
.btn.ghost {
  padding: 10px 18px;
  background: var(--dm-surface-white-60);
  border: 1px solid var(--dm-border-violet-45);
  font-size: 13px;
  font-weight: 500;
  color: var(--dm-text-heading);
}
.btn.ghost:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}

@media (prefers-reduced-motion: reduce) {
  .dot.running {
    animation: none;
  }
  .gauge-fill {
    transition: none;
  }
}
</style>
