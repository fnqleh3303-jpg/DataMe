<!--
  ProfileView = 내 프로필 페이지 ('/profile')
  Figma: 5-1-a. 프로필(종합) = 231:1115 / 5-1. 내 프로필 = 231:726

  두 시안은 사실 한 화면의 두 상태다.
    · 종합  → "말습관 상세" 가 혼자 전체 폭
    · 관계  → 왼쪽에 "OO인 나" 가 생기고 말습관 상세가 그만큼 좁아진다
  그래서 화면 하나로 만들고 탭으로 상태를 바꾼다.

  ⚠️ 시안 값이 1.3672배로 확대돼 있어 ÷1.3672 한 값으로 옮겼다.
     (Inner 1400 → 1024, 본문 1334.375 → 976 — 4-3 화면과 같은 격자)

  ⚠️ 관계별 데이터는 아직 더미다. 백엔드가 붙으면 relationData 만 API 응답으로
     교체하면 된다. (9번 공유 설정 화면과 같은 값을 쓴다)

  관계를 바꾸면 육각형 점수 · 관계인 나 막대 · AI 한마디 · 단어 사용 횟수가 함께 바뀐다.
  육각형은 SVG 라 CSS 로 보간되지 않으므로 점수를 직접 굴려 부드럽게 잇는다 (5-2 와 같은 방식).
-->
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import ProfileIdentityCard from '@/components/profile/ProfileIdentityCard.vue'
import RelationTabs from '@/components/profile/RelationTabs.vue'
import SpectrumCard from '@/components/review/SpectrumCard.vue'
import FriendCompareCard from '@/components/review/FriendCompareCard.vue'
import WordHabitCard from '@/components/review/WordHabitCard.vue'
import PublicConvoList from '@/components/friend/PublicConvoList.vue'
import PublicConvoDetail from '@/components/friend/PublicConvoDetail.vue'
import { usePublicConvoStore } from '@/stores/publicConvos'
import { subjectParticle } from '@/utils/korean'

const tabs = [
  { key: 'all', label: '종합' },
  { key: 'friend', label: '친구' },
  { key: 'lover', label: '연인' },
  { key: 'family', label: '가족' },
  { key: 'coworker', label: '동료' },
  { key: 'etc', label: '기타' },
]

// 기본값은 종합
const activeTab = ref('all')
const isAll = computed(() => activeTab.value === 'all')

// ── 종합 상태 데이터 ──────────────────────────────
// 16개 단어 (시안 231:1294). x/y 는 구름 상자 기준 중심 위치(%)
const allWords = [
  { text: '근데', count: 1240, size: 44, x: 14, y: 16, bold: true },
  { text: '진짜', count: 986, size: 38, x: 40, y: 13, bold: true },
  { text: '좋겠습니다', count: 754, size: 26, x: 72, y: 17.3, bold: true },
  { text: '아니', count: 621, size: 20, x: 6, y: 51.4, bold: true },
  { text: '할인', count: 610, size: 22, x: 90, y: 26, bold: true },
  { text: 'ㅋㅋ', count: 543, size: 24, x: 26, y: 47.6, bold: true },
  { text: '다양한', count: 400, size: 20, x: 53, y: 51.4, bold: true },
  { text: '약간', count: 390, size: 19, x: 83, y: 54.5, bold: true },
  { text: '오늘', count: 305, size: 15, x: 14, y: 79.3, bold: false },
  { text: '그냥', count: 280, size: 14, x: 33, y: 77.5, bold: false },
  { text: '맞아', count: 250, size: 13, x: 47, y: 82.6, bold: false },
  { text: '진심', count: 220, size: 13, x: 62, y: 79.6, bold: false },
  { text: '완전', count: 200, size: 12, x: 75, y: 82.9, bold: false },
  { text: '그럼', count: 190, size: 12, x: 5, y: 27.9, bold: false },
  { text: '쿠폰', count: 150, size: 11, x: 92, y: 78, bold: false },
  { text: '근처', count: 130, size: 11, x: 60, y: 30, bold: false },
]

// ── 관계 상태 데이터 (시안 231:1090 — 7개 단어) ──
const relationWords = [
  { text: '근데', count: 1240, size: 30, x: 61.9, y: 22.8, bold: true },
  { text: '진짜', count: 986, size: 24, x: 23.9, y: 49.3, bold: true },
  { text: '약간', count: 754, size: 18, x: 80, y: 57.8, bold: true },
  { text: '아니', count: 621, size: 16, x: 19.9, y: 18.2, bold: true },
  { text: 'ㅋㅋ', count: 543, size: 15, x: 55, y: 81.5, bold: true },
  { text: '오늘', count: 305, size: 12, x: 9.9, y: 82.3, bold: false },
  { text: '그냥', count: 280, size: 11, x: 85, y: 17.4, bold: false },
]

/*
  육각형 6개 축 (순서가 꼭짓점 순서 — 12시부터 시계 방향)
  color 는 관계인 나 막대에 쓰는 --dm-brand-* 토큰 이름.
*/
const axes = [
  { key: 'stability', label: '관계 안정성', color: 'violet' },
  { key: 'energy', label: '성향 에너지', color: 'mint' },
  { key: 'empathy', label: '공감 반응', color: 'coral' },
  { key: 'speed', label: '답장 속도', color: 'violet' },
  { key: 'participation', label: '대화 참여도', color: 'mint' },
  { key: 'expression', label: '표현 풍부도', color: 'coral' },
]

/*
  ⚠️ 관계별 값은 모두 더미다. 9번 공유 설정 화면과 같은 값을 쓴다.
     scores  — 육각형 점수 · 관계인 나 막대
     comment — AI 한마디 (유형 이름 + 설명)
     counts  — 말습관 단어 7개의 사용 횟수 (relationWords 순서)
*/
const OVERALL = {
  name: '종합',
  scores: { stability: 72, energy: 64, empathy: 81, speed: 43, participation: 68, expression: 75 },
  comment: {
    title: '답장은 진심인 고양이형',
    description:
      '먼저 말을 꺼내는 건 조심스럽지만, 대화를 시작하면 상대의 이야기를 오래 들어주는 편이에요.',
  },
}

const relationData = {
  friend: {
    name: '친구',
    summary: '친구 관계에서 농담이 늘어요',
    scores: {
      stability: 78,
      energy: 71,
      empathy: 84,
      speed: 58,
      participation: 74,
      expression: 80,
    },
    comment: {
      title: '조용한 분위기 메이커',
      description: '친구와 있을 때는 농담이 늘고 답장도 빨라져요.',
    },
    counts: [1240, 986, 754, 621, 543, 305, 280],
  },
  lover: {
    name: '연인',
    summary: '연인 관계에서 표현이 풍부해져요',
    scores: {
      stability: 74,
      energy: 68,
      empathy: 88,
      speed: 66,
      participation: 71,
      expression: 90,
    },
    comment: {
      title: '표현이 풍부해지는 사람',
      description: '연인과의 대화에서는 감정을 그대로 말하는 편이에요.',
    },
    counts: [980, 870, 640, 520, 810, 460, 190],
  },
  family: {
    name: '가족',
    summary: '가족 관계에서는 답장이 느긋해요',
    scores: {
      stability: 81,
      energy: 52,
      empathy: 70,
      speed: 31,
      participation: 55,
      expression: 58,
    },
    comment: {
      title: '느긋하게 챙기는 사람',
      description: '답장은 느긋하지만 필요한 이야기는 꼭 짚어요.',
    },
    counts: [610, 430, 380, 290, 150, 520, 210],
  },
  coworker: {
    name: '동료',
    summary: '동료 관계에서는 말이 간결해져요',
    scores: {
      stability: 69,
      energy: 58,
      empathy: 62,
      speed: 72,
      participation: 60,
      expression: 45,
    },
    comment: {
      title: '말이 간결해지는 사람',
      description: '일 이야기에서는 결론부터 짧게 말해요.',
    },
    counts: [720, 240, 660, 180, 90, 410, 350],
  },
  etc: {
    name: '기타',
    summary: '관계에 따라 말투가 조금씩 달라요',
    scores: {
      stability: 70,
      energy: 60,
      empathy: 72,
      speed: 50,
      participation: 62,
      expression: 64,
    },
    comment: {
      title: '상황에 맞추는 사람',
      description: '관계에 따라 말투가 조금씩 달라져요.',
    },
    counts: [840, 610, 500, 470, 330, 260, 220],
  },
}

const current = computed(() => relationData[activeTab.value] ?? null)

/*
  종합으로 돌아갈 때 카드를 바로 지우면 "빈 상자"가 줄어드는 것처럼 보인다.
  마지막으로 봤던 관계를 기억해 두고, 줄어드는 동안에도 내용을 그대로 유지한다.
*/
const lastRelation = ref('friend')
watch(activeTab, (key) => {
  if (key !== 'all') lastRelation.value = key
})
const slotRelation = computed(() => relationData[lastRelation.value])

const profileMeta = computed(() =>
  isAll.value
    ? '전체 대화 12,480개 · 2026.07.20 업데이트'
    : `${current.value.name} 대화 12,480개 · 2026.07.20 업데이트`,
)

// 지금 보고 있는 관계의 값 (종합이면 OVERALL)
const shownData = computed(() => (isAll.value ? OVERALL : current.value))

/*
  관계를 바꿀 때 육각형이 툭 바뀌지 않게 점수를 보간한다.
  (SVG points 는 CSS 로 애니메이션되지 않아 직접 굴린다 — 5-2 와 같은 방식)
*/
const TWEEN_MS = 650
const shownScores = ref({ ...OVERALL.scores })
let frame = null
const reduceMotion =
  typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

watch(
  () => shownData.value.scores,
  (to) => {
    if (reduceMotion) {
      shownScores.value = { ...to }
      return
    }
    const from = { ...shownScores.value }
    const start = performance.now()
    cancelAnimationFrame(frame)
    const step = (stamp) => {
      const t = Math.min((stamp - start) / TWEEN_MS, 1)
      // easeInOutCubic
      const e = t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2
      const next = {}
      for (const key in to) next[key] = from[key] + (to[key] - from[key]) * e
      shownScores.value = next
      if (t < 1) frame = requestAnimationFrame(step)
    }
    frame = requestAnimationFrame(step)
  },
)
onBeforeUnmount(() => cancelAnimationFrame(frame))

const metrics = computed(() =>
  axes.map((axis) => ({ ...axis, score: Math.round(shownScores.value[axis.key]) })),
)

// 가장 높은 축을 요약 문구로 (관계를 바꾸면 함께 바뀐다)
const spectrumSummary = computed(() => {
  const top = metrics.value.reduce((best, m) => (m.score > best.score ? m : best))
  return `${top.label}${subjectParticle(top.label)} ${top.score}점으로 가장 높아요`
})

/*
  관계인 나 — 왼쪽 연한 막대는 종합 점수, 오른쪽은 그 관계 점수.
  종합으로 돌아가는 동안에도 내용이 남아 있어야 하므로 lastRelation 을 따른다.
*/
const compareGroups = computed(() =>
  axes.map((axis) => ({
    label: axis.label,
    color: axis.color,
    all: OVERALL.scores[axis.key],
    friend: relationData[lastRelation.value].scores[axis.key],
  })),
)

// 말습관 단어 — 관계를 고르면 사용 횟수가 그 관계 값으로 바뀐다
const habitWords = computed(() => {
  if (isAll.value) return allWords
  const counts = relationData[lastRelation.value].counts
  return relationWords.map((word, index) => ({ ...word, count: counts[index] ?? word.count }))
})

// 6개 축에 붙는 유형 — 축 이름이라 관계와 무관하게 같다 (시안 231:1265)
// 설명은 임시 문구 (분석 결과 API 가 붙으면 교체)
const types = [
  { label: '안정형', desc: '기복 없이 한결같은 온도로 대화를 이어가는 유형이에요.' },
  { label: '공주형', desc: '애교와 투정으로 자연스럽게 대화의 중심에 서는 유형이에요.' },
  { label: '천사형', desc: '상대를 먼저 배려하고 다정하게 위로하는 유형이에요.' },
  { label: '거북이형', desc: '답장은 느긋해도 한 번을 보내도 진심을 담는 유형이에요.' },
  { label: '진행자형', desc: '화제를 던지고 흐름을 정리하며 대화를 이끄는 유형이에요.' },
  { label: '다채형', desc: '상대와 상황에 따라 말투가 다양하게 바뀌는 유형이에요.' },
]

/*
  ── 맨 아래: 내가 공개한 대화 ─────────────────
  9번 공유 설정 화면과 같은 목록·상세 부품을 쓴다 (대화 데이터도 같은 스토어).
  위 관계 탭을 따라가서, 관계를 고르면 그 관계로 공개한 대화만 남는다.
*/
const publicConvoStore = usePublicConvoStore()

const visibleConvos = computed(() =>
  isAll.value
    ? publicConvoStore.convos
    : publicConvoStore.convos.filter((convo) => convo.view === activeTab.value),
)

// 누른 대화 (null 이면 상세가 닫힌 상태)
const pickedConvo = ref(null)
// 관계를 바꾸면 목록이 달라지므로 열려 있던 상세는 닫는다
watch(activeTab, () => {
  pickedConvo.value = null
})
</script>

<template>
  <div class="page">
    <div class="container">
      <div class="body">
        <!-- 이름 + AI 한마디를 한 박스에 (스펙트럼 카드와 같은 모양, 그라데이션 없음) -->
        <ProfileIdentityCard
          :label="`${shownData.name} 관계 프로필 · 완성도 68%`"
          name="홍길동"
          :meta="profileMeta"
          :comment-title="shownData.comment.title"
          :comment-description="shownData.comment.description"
        />

        <RelationTabs v-model="activeTab" :tabs="tabs" />

        <!-- 상세로 갈 때 지금 보고 있는 관계를 실어 보낸다 (상세에는 관계 선택이 없다) -->
        <SpectrumCard
          :metrics="metrics"
          :types="types"
          :summary="spectrumSummary"
          :to="`/spectrum?relation=${activeTab}`"
        />

        <div class="two-col">
          <!--
            관계를 고르면 왼쪽에서 폭이 자라며 나타나고,
            종합으로 돌아가면 폭이 0 으로 줄며 사라진다.
            안쪽 카드는 폭을 고정해 애니메이션 중 글자가 다시 줄바꿈되지 않게 했다.
          -->
          <div class="relation-slot" :class="{ open: !isAll }" :aria-hidden="isAll">
            <FriendCompareCard
              :title="`${slotRelation.name}인 나`"
              :groups="compareGroups"
              :summary="slotRelation.summary"
              foot="종합 프로필과 차이 보기"
              to="/friend-me"
            />
          </div>

          <WordHabitCard
            :words="habitWords"
            :cloud-width="null"
            :cloud-height="isAll ? 220 : 170"
            summary="“진짜”와 “근데”를 자주 써요"
            to="/word-habit"
          />
        </div>

        <!--
          맨 아래: 내가 공개를 허락한 대화.
          9번 공유 설정 화면과 같은 부품·같은 데이터라 두 화면이 어긋나지 않는다.
        -->
        <PublicConvoList
          scope="me"
          name="홍길동"
          :convos="visibleConvos"
          :view-label="isAll ? '' : current.name"
          @open="pickedConvo = $event"
        />
      </div>
    </div>

    <!-- 대화를 누르면 페이지를 옮기지 않고 가운데 모달로 뜬다 (좋아요·싫어요도 여기서) -->
    <PublicConvoDetail
      :convo="pickedConvo"
      scope="me"
      name="홍길동"
      :relation="isAll ? '종합' : current.name"
      @close="pickedConvo = null"
    />
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding-bottom: 64px;
}

/* 시안 Inner 1400 ÷ 1.3672 = 1024 */
.container {
  width: min(1024px, 100% - 48px);
}

.body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 24px;
}

.two-col {
  display: flex;
  align-items: stretch;
  gap: 0;
}

/* 관계 카드 자리 — 폭이 0 ↔ 482px 로 애니메이션된다 */
.relation-slot {
  flex: 0 0 0;
  min-width: 0;
  display: flex;
  opacity: 0;
  overflow: hidden;
  transition:
    flex-basis 0.45s cubic-bezier(0.4, 0, 0.2, 1),
    margin-right 0.45s cubic-bezier(0.4, 0, 0.2, 1),
    opacity 0.3s ease;
}
.relation-slot.open {
  /* 976 = 482 + 12 + 482 */
  flex-basis: 482px;
  margin-right: 12px;
  opacity: 1;
}
/* 폭을 고정해 두면 슬롯이 좁아질 때 글자가 다시 배치되지 않고 잘려서 자연스럽다 */
.relation-slot > * {
  flex: 0 0 482px;
  width: 482px;
}

@media (prefers-reduced-motion: reduce) {
  .relation-slot {
    transition: none;
  }
}

@media (max-width: 1000px) {
  /* 좁은 화면에서는 위아래로 쌓는다 (폭 애니메이션 대신 그냥 보이기) */
  .two-col {
    flex-direction: column;
    gap: 12px;
  }
  .relation-slot {
    flex: 0 0 auto;
    opacity: 1;
    transition: none;
  }
  .relation-slot:not(.open) {
    display: none;
  }
  .relation-slot.open {
    margin-right: 0;
  }
  .relation-slot > * {
    flex: 1;
    width: auto;
  }
}

@media (max-width: 640px) {
  .body {
    padding-inline: 0;
  }
}
</style>
