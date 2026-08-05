<!--
  FriendMeDetailView = 친구인 나 상세 ('/friend-me')
  Figma: 5-3. 친구인 나 상세 (Relationship Prism) = 235:738

  ⚠️ 시안 값이 1.35배로 확대돼 있어 ÷1.35 한 값으로 옮겼다.
     (Column 810 → 600, 본문 745.2 → 552)

  "종합 프로필과의 차이" 카드의 `종합 35 → 친구 48` 에서
  시안은 `친구 48` 이 항상 강조(14px Bold #6b4da6)돼 있지만,
  요청대로 평소에는 `종합` 과 같은 모습이고 카드에 마우스를 올릴 때만 강조된다.
  글자 굵기가 바뀌어도 줄이 밀리지 않도록 값 칸에 최소 폭을 잡아뒀다.
-->
<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { RELATION_LABELS, fetchRelationComparison, resolveRelationId } from '@/api/profile'

// 프로필에서 고른 관계 (?relation=friend) — 없거나 이상하면 친구
const route = useRoute()
const relation = RELATION_LABELS[route.query.relation] ? String(route.query.relation) : 'friend'
const relationLabel = RELATION_LABELS[relation]

/*
  종합 대비 이 관계의 차이는 GET /profiles/me/relations/{id}/comparison 이 준다.
  응답에 종합 점수·관계 점수·차이·설명이 모두 들어 있어 화면에서 계산할 게 없다.
*/
const comparison = ref(null)
const loading = ref(true)
const loadError = ref('')

onMounted(async () => {
  try {
    const relationId = await resolveRelationId(relation)
    if (relationId) comparison.value = await fetchRelationComparison(relationId)
  } catch (error) {
    loadError.value = error?.message ?? '비교 결과를 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
})

const summary = computed(() => ({
  label: `${relationLabel} 관계에서의 나`,
  lines: [comparison.value?.conversationType, comparison.value?.conversationTypeIntro].filter(
    Boolean,
  ),
}))

/*
  차이가 큰 축부터 보여준다 — 무엇이 달라졌는지가 먼저 눈에 들어오도록.
  (서버는 6개 축을 모두 주지만 화면은 위에서부터 읽히면 된다)
*/
const diffs = computed(() =>
  [...(comparison.value?.metrics ?? [])]
    .sort((a, b) => Math.abs(b.difference) - Math.abs(a.difference))
    .map((metric) => ({
      key: metric.code,
      label: metric.label,
      all: metric.overallScore,
      friend: metric.relationScore,
      note: metric.insight ?? '',
    })),
)

const hasProfile = computed(() => diffs.value.length > 0)
</script>

<template>
  <div class="page">
    <div class="column">
      <h1 class="title">{{ relationLabel }}인 나</h1>

      <p v-if="loadError" class="notice">{{ loadError }}</p>
      <p v-else-if="loading" class="notice">불러오는 중이에요…</p>
      <p v-else-if="!hasProfile" class="notice">
        이 관계의 분석 결과가 아직 없어요. 메인 화면에서 대화를 업로드하면 분석이 시작돼요.
      </p>

      <section class="summary">
        <p class="summary-label">{{ summary.label }}</p>
        <p class="summary-head">
          <span v-for="line in summary.lines" :key="line" class="summary-line">{{ line }}</span>
        </p>
      </section>

      <h2 class="diff-title">종합 프로필과의 차이</h2>

      <ul class="diffs">
        <li v-for="diff in diffs" :key="diff.key" class="diff">
          <div class="top">
            <span class="diff-label">{{ diff.label }}</span>
            <span class="vals">
              <span class="val">종합 {{ diff.all }}</span>
              <span class="arrow">→</span>
              <!--
                카드에 마우스를 올리면 이 값이 강조된다.
                글자 굵기는 CSS 로 보간되지 않으므로 일반/굵은 두 겹을 겹쳐 두고
                투명도를 교차시켜 부드럽게 바꾼다. (폭은 굵은 쪽에 맞춰져 밀림이 없다)
              -->
              <span class="val friend">
                <span class="plain">{{ relationLabel }} {{ diff.friend }}</span>
                <span class="strong" aria-hidden="true">{{ relationLabel }} {{ diff.friend }}</span>
              </span>
            </span>
          </div>

          <div class="bars">
            <div class="bar-group">
              <span class="bar-label">종합</span>
              <div class="track">
                <div class="fill all" :style="{ width: `${diff.all}%` }" />
              </div>
            </div>
            <div class="bar-group">
              <span class="bar-label">{{ relationLabel }}</span>
              <div class="track">
                <div class="fill friend-fill" :style="{ width: `${diff.friend}%` }" />
              </div>
            </div>
          </div>

          <p class="note">{{ diff.note }}</p>
        </li>
      </ul>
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

/* 시안 Column 810 ÷ 1.35 = 600 */
.column {
  width: min(600px, 100% - 48px);
  padding: 24px 0 48px;
}

.title {
  margin-top: 24px;
  font-size: 25px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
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

.diff-title {
  margin-top: 24px;
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.diffs {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

.diff {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 12px;
  background: var(--dm-surface-white-65);
  /* 마우스를 올리면 살짝 커지며 떠오른다 (transform 이라 옆 카드 배치는 그대로) */
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.diff:hover {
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
.diff-label {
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
/*
  평소에는 '종합' 과 똑같이 보이고, 카드에 마우스를 올릴 때만 강조된다.
  두 겹을 같은 칸에 겹쳐 두므로 칸 폭은 굵은 쪽 기준으로 잡힌다 → 밀림이 없다.
*/
.val.friend {
  display: grid;
  justify-items: end;
}
.val.friend > span {
  grid-area: 1 / 1;
  transition: opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}
.val.friend .plain {
  opacity: 1;
}
.val.friend .strong {
  opacity: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--dm-brand-purple);
}
.diff:hover .val.friend .plain {
  opacity: 0;
}
.diff:hover .val.friend .strong {
  opacity: 1;
}

/* 움직임을 줄이는 설정이면 크기는 그대로 두고 색만 바뀐다 */
@media (prefers-reduced-motion: reduce) {
  .diff,
  .val.friend > span {
    transition: none;
  }
  .diff:hover {
    transform: none;
  }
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
}
/* 종합은 연한 단색, 친구는 브랜드 그라데이션 (시안 그대로) */
.fill.all {
  background: var(--dm-brand-violet);
  opacity: 0.7;
}
.fill.friend-fill {
  background: var(--dm-gradient-brand);
}

.note {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
</style>
