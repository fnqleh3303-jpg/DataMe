<!--
  TodayInsightCard = "오늘의 발견"
  시안: design_handoff_home_layout (본문 2번)

  관계별 비교 API(GET /profiles/me/relations/{id}/comparison)가 주는 지표 중
  종합과 가장 크게 다른 것을 골라 문장 + 막대 그래프로 보여준다.

  시안 배치 — 2열(1fr 1fr, gap 24px, 가운데 정렬)
    왼쪽  문장 22px/800 (강조 숫자만 브랜드 보라)
    오른쪽 막대 2줄 (트랙 8px, 종합은 옅은 보라, 내 관계는 브랜드 그라데이션)

  ⚠️ 매일 다른 발견이 뜨도록 "날짜"로 고른다. 같은 날 몇 번을 들어와도
     같은 발견이 보이고, 내일이면 다음 것으로 넘어간다.
-->
<script setup>
import { computed } from 'vue'
import HomeCard from '@/components/home/HomeCard.vue'
import { subjectParticle } from '@/utils/korean'

const props = defineProps({
  /*
    [{ relationKey, relationName, label, overallScore, relationScore, difference }]
    HomeView 가 관계별 comparison 을 모아 넘겨준다. 차이가 큰 것부터 정렬돼 있다.
  */
  candidates: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
})

// 오늘 날짜를 씨앗으로 후보 중 하나를 고른다
const picked = computed(() => {
  if (!props.candidates.length) return null
  const today = new Date()
  const dayNumber = Math.floor(
    new Date(today.getFullYear(), today.getMonth(), today.getDate()).getTime() / 86400000,
  )
  return props.candidates[dayNumber % props.candidates.length]
})

const higher = computed(() => (picked.value?.difference ?? 0) >= 0)
const gap = computed(() => Math.abs(picked.value?.difference ?? 0))

// 관계 상세로 갈 주소 (스펙트럼 화면이 ?relation= 을 받는다)
const to = computed(() => (picked.value ? `/spectrum?relation=${picked.value.relationKey}` : ''))
</script>

<template>
  <HomeCard title="오늘의 발견" :action-label="picked ? '스펙트럼 보기' : ''" :action-to="to">
    <p v-if="loading" class="empty">내 프로필에서 발견을 찾고 있어요…</p>

    <div v-else-if="picked" class="split">
      <!-- 왼쪽: 문장 -->
      <!--
        지표 이름은 받침이 있는 것과 없는 것이 섞여 있다.
          "관계 안정성이" · "공감 반응이"   (받침 O)
          "성향 에너지가" · "답장 속도가"   (받침 X)
        그래서 조사를 글자에 맞춰 붙인다. (에게는 은 받침과 무관해 그대로 둔다)
      -->
      <p class="sentence">
        {{ picked.relationName }}에게는 {{ picked.label }}{{ subjectParticle(picked.label) }}<br />
        <em>{{ gap }}점</em> {{ higher ? '더 높아요' : '더 낮아요' }}
      </p>

      <!-- 오른쪽: 막대 비교 (100점 기준) -->
      <div class="chart">
        <div class="bar-row">
          <span class="bar-name">종합</span>
          <div class="track">
            <div class="fill overall" :style="{ width: `${picked.overallScore}%` }" />
          </div>
          <span class="bar-score">{{ picked.overallScore }}</span>
        </div>

        <div class="bar-row">
          <span class="bar-name strong">{{ picked.relationName }}</span>
          <div class="track">
            <div class="fill mine" :style="{ width: `${picked.relationScore}%` }" />
          </div>
          <span class="bar-score strong">{{ picked.relationScore }}</span>
        </div>
      </div>
    </div>

    <p v-else class="empty">대화를 올리고 분석이 끝나면 관계마다 달라지는 내 모습을 알려드려요.</p>
  </HomeCard>
</template>

<style scoped>
/* 시안: 2열 · gap 24 · 가운데 정렬 */
.split {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 24px;
  align-items: center;
}

/* 시안 22px/800 — 강조 숫자만 색을 준다 */
.sentence {
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.4;
  color: var(--dm-violet-18);
  word-break: keep-all;
}
.sentence em {
  font-style: normal;
  color: var(--dm-brand-purple);
}

.chart {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.bar-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.bar-name {
  flex-shrink: 0;
  width: 34px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: right;
}
.bar-name.strong {
  font-weight: 700;
  color: var(--dm-text-heading);
}
/* 시안 트랙 8px */
.track {
  flex: 1;
  min-width: 0;
  height: 8px;
  border-radius: 999px;
  background: rgba(184, 166, 232, 0.15);
  overflow: hidden;
}
.fill {
  height: 8px;
  border-radius: 999px;
  transition: width 0.6s cubic-bezier(0.22, 1, 0.36, 1);
}
.fill.overall {
  background: rgba(184, 166, 232, 0.65);
}
.fill.mine {
  background: var(--dm-gradient-brand);
}
.bar-score {
  flex-shrink: 0;
  min-width: 22px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: right;
}
.bar-score.strong {
  font-weight: 800;
  color: var(--dm-text-heading);
}

.empty {
  font-size: 13px;
  line-height: 1.6;
  color: var(--dm-text-muted);
  word-break: keep-all;
}

/* 좁아지면 문장 아래로 그래프를 내린다 */
@media (max-width: 720px) {
  .split {
    grid-template-columns: 1fr;
    gap: 16px;
  }
  .sentence {
    font-size: 20px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .fill {
    transition: none;
  }
}
</style>
