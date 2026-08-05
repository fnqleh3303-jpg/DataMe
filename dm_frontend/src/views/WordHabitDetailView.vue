<!--
  WordHabitDetailView = 말습관 상세 ('/word-habit')
  Figma: 5-4. 말습관 상세 (Relationship Prism) = 235:835

  ⚠️ 시안 값이 1.35배로 확대돼 있어 ÷1.35 한 값으로 옮겼다.
     (Column 810 → 600, 본문 745.2 → 552, 구름 756×459 → 560×340)

  카드 오른쪽 위 버튼 3개로 보기를 바꾼다.
    · 버블   — 떠다니는 단어. 잡아서 끌고 던질 수 있다 (벽에 튕기고 서로 밀어냄)
    · 세로   — 사용량을 세로 막대로
    · 가로   — 순위·단어·막대·횟수 한 줄씩 (시안의 숨은 TopWords 구성)
-->
<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { RELATION_LABELS, fetchWordHabits, resolveRelationId } from '@/api/profile'
import WordCloudField from '@/components/word/WordCloudField.vue'
import WordFrequencyChart from '@/components/word/WordFrequencyChart.vue'
import iconBubble from '@/assets/icons/view-bubble.svg'
import iconVBar from '@/assets/icons/view-vbar.svg'
import iconHBar from '@/assets/icons/view-hbar.svg'

const views = [
  { key: 'bubble', label: '버블로 보기', icon: iconBubble },
  { key: 'vertical', label: '세로 그래프로 보기', icon: iconVBar },
  { key: 'horizontal', label: '가로 그래프로 보기', icon: iconHBar },
]
const activeView = ref('bubble')

/*
  ── 배치 틀 ──────────────────────────────────
  단어 위치·글자 크기는 시안이 정한 자리를 그대로 쓰고, 어떤 단어가 몇 번
  쓰였는지만 서버 값으로 채운다. (x/y 는 구름 상자 560×340 기준 중심 위치 %)
*/
const SLOTS = [
  { size: 52, x: 30, y: 21.9, bold: true },
  { size: 44, x: 68.1, y: 16.8, bold: true },
  { size: 34, x: 50, y: 51, bold: true },
  { size: 26, x: 16, y: 54.9, bold: true },
  { size: 30, x: 84, y: 48.5, bold: true },
  { size: 18, x: 29.9, y: 77.9, bold: true },
  { size: 20, x: 62, y: 79.6, bold: true },
  { size: 14, x: 10, y: 18.4, bold: false },
  { size: 13, x: 88, y: 84.5, bold: false },
  { size: 13, x: 44, y: 12.5, bold: false },
  { size: 12, x: 9.9, y: 88.5, bold: false },
  { size: 11, x: 92, y: 28.7, bold: false },
]

// 프로필에서 고른 관계 (?relation=friend) — 없거나 이상하면 종합
const route = useRoute()
const relation = RELATION_LABELS[route.query.relation] ? String(route.query.relation) : 'all'
const relationLabel = RELATION_LABELS[relation]

const habits = ref(null)
const loading = ref(true)
const loadError = ref('')

onMounted(async () => {
  try {
    const relationId = await resolveRelationId(relation)
    if (relationId) habits.value = await fetchWordHabits(relationId)
  } catch (error) {
    loadError.value = error?.message ?? '말습관을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
})

// 많이 쓴 단어부터 배치 틀에 채운다 (칸보다 많으면 잘라낸다)
const words = computed(() =>
  SLOTS.map((slot, index) => {
    const item = habits.value?.wordCount?.[index]
    return item ? { ...slot, text: item.word, count: item.count } : null
  }).filter(Boolean),
)

const hasProfile = computed(() => words.value.length > 0)

// 서버 wordAnalysis → 화면 숫자 네 칸
const stats = computed(() => {
  const a = habits.value?.wordAnalysis
  if (!a) return []
  return [
    { label: '질문으로 끝나는 문장', value: `${a.questionRate}%` },
    { label: '공감 표현 하루 평균', value: `${a.empathyDayAvg}회` },
    { label: 'ㅋㅋ 사용 비중', value: `${a.lmaoRate}%` },
    { label: 'ㅎㅎ 사용 비중', value: `${a.lolRate}%` },
  ]
})

// AI 가 붙인 관찰 문장 (없으면 비워둔다)
const observation = computed(() => habits.value?.wordAnalysis?.observation ?? '')
const aiAnalysis = computed(() => habits.value?.wordAnalysis?.aiAnalysis ?? '')

const feedbacks = ['맞아요', '애매해요', '아니에요']
const picked = ref(null)
</script>

<template>
  <div class="page">
    <div class="column">
      <section class="card">
        <header class="head">
          <h1 class="card-title">
            # 자주 쓰는 단어
            <!-- 프로필에서 고른 관계 표시 (여기서는 바꿀 수 없다) -->
            <span class="relation-pill">{{ relationLabel }}</span>
          </h1>
          <div class="tabs" role="tablist">
            <button
              v-for="view in views"
              :key="view.key"
              type="button"
              role="tab"
              class="tab"
              :class="{ active: activeView === view.key }"
              :aria-selected="activeView === view.key"
              :aria-label="view.label"
              :title="view.label"
              @click="activeView = view.key"
            >
              <img :src="view.icon" alt="" />
            </button>
          </div>
        </header>

        <p v-if="loadError" class="notice">{{ loadError }}</p>
        <p v-else-if="loading" class="notice">불러오는 중이에요…</p>
        <p v-else-if="!hasProfile" class="notice">
          이 관계의 분석 결과가 아직 없어요. 메인 화면에서 대화를 업로드하면 분석이 시작돼요.
        </p>

        <!-- 버블: 잡아서 던질 수 있는 단어 구름 -->
        <WordCloudField
          v-else-if="activeView === 'bubble'"
          :words="words"
          :width="560"
          :height="340"
          :count-size="9"
          :tinted="false"
        />
        <!-- 세로 / 가로 막대 -->
        <WordFrequencyChart v-else :words="words" :orientation="activeView" :height="340" />
      </section>

      <ul class="stats">
        <li v-for="stat in stats" :key="stat.label" class="stat">
          <span class="stat-label">{{ stat.label }}</span>
          <span class="stat-value">{{ stat.value }}</span>
        </li>
      </ul>

      <section v-if="observation || aiAnalysis" class="obs">
        <div v-if="observation" class="obs-card observation">
          <p class="obs-tag">관찰</p>
          <p class="obs-body">{{ observation }}</p>
        </div>
        <div v-if="aiAnalysis" class="obs-card interp">
          <p class="obs-tag">AI 해석</p>
          <p class="obs-body">{{ aiAnalysis }}</p>
          <p class="obs-note">이 해석은 데이터 기반 추정이에요. 상황에 따라 다를 수 있어요.</p>
        </div>
      </section>

      <section class="feedback">
        <p class="fb-title">이 분석이 나와 맞나요?</p>
        <div class="fb-chips">
          <button
            v-for="label in feedbacks"
            :key="label"
            type="button"
            class="fb-chip"
            :class="{ picked: picked === label }"
            @click="picked = picked === label ? null : label"
          >
            {{ label }}
          </button>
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
/* 제목 옆 관계 표시 */
.relation-pill {
  margin-left: 8px;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--dm-surface-violet-16);
  font-size: 12px;
  font-weight: 500;
  color: var(--dm-text-heading);
  vertical-align: middle;
}

.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

/* 시안 Column 810 ÷ 1.35 = 600 */
.column {
  display: flex;
  flex-direction: column;
  gap: 24px;
  width: min(600px, 100% - 48px);
  padding: 24px 0 48px;
}

.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 16px;
  background: var(--dm-surface-white-65);
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.card-title {
  flex: 1;
  min-width: 0;
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.tabs {
  display: flex;
  gap: 2px;
  padding: 3px;
  border-radius: 10px;
  background: var(--dm-surface-violet-12);
}
.tab {
  display: grid;
  place-items: center;
  padding: 7px 8px;
  border: none;
  border-radius: 7px;
  background: transparent;
  cursor: pointer;
  transition:
    background 0.2s,
    box-shadow 0.2s;
}
.tab img {
  display: block;
  width: 15px;
  height: 15px;
}
.tab:hover:not(.active) {
  background: var(--dm-surface-violet-15);
}
.tab.active {
  background: var(--dm-surface-violet-18);
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08);
}

.stats {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.stat {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
}
.stat-label {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.stat-value {
  font-size: 22px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
}

.obs {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.obs-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px;
  border-radius: 12px;
}
.obs-card.observation {
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  background: var(--dm-surface-violet-14);
}
.obs-card.interp {
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  background: var(--dm-surface-white-50);
}
.obs-tag {
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  letter-spacing: 1px;
  color: var(--dm-text-muted);
}
.obs-body {
  font-size: 14px;
  line-height: 22px;
  color: var(--dm-text-heading);
}
.obs-note {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.feedback {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.fb-title {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.fb-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.fb-chip {
  padding: 10px 16px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 999px;
  background: var(--dm-surface-white-50);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s;
}
.fb-chip:hover:not(.picked) {
  color: var(--dm-brand-purple);
}
/* 고른 답은 브랜드 그라데이션으로 (시안에 없는 상태 — 눌렀는지 보이게 추가) */
.fb-chip.picked {
  box-shadow: none;
  background: var(--dm-gradient-brand);
  color: #fff;
}
</style>
