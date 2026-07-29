<!--
  ProfileView = 내 프로필 페이지 ('/profile')
  Figma: 5-1-a. 프로필(종합) = 231:1115 / 5-1. 내 프로필 = 231:726

  두 시안은 사실 한 화면의 두 상태다.
    · 종합  → "말습관 상세" 가 혼자 전체 폭
    · 관계  → 왼쪽에 "OO인 나" 가 생기고 말습관 상세가 그만큼 좁아진다
  그래서 화면 하나로 만들고 탭으로 상태를 바꾼다.

  ⚠️ 시안 값이 1.3672배로 확대돼 있어 ÷1.3672 한 값으로 옮겼다.
     (Inner 1400 → 1024, 본문 1334.375 → 976 — 4-3 화면과 같은 격자)

  ⚠️ 관계별 데이터는 아직 더미다. 시안에 정의된 건 "친구" 뿐이라
     나머지 관계는 같은 수치를 쓰고 문구만 바꿔뒀다.
     백엔드가 붙으면 relationData 만 API 응답으로 교체하면 된다.
-->
<script setup>
import { computed, ref, watch } from 'vue'
import ProfileHeader from '@/components/profile/ProfileHeader.vue'
import AiCommentCard from '@/components/profile/AiCommentCard.vue'
import RelationTabs from '@/components/profile/RelationTabs.vue'
import SpectrumCard from '@/components/review/SpectrumCard.vue'
import FriendCompareCard from '@/components/review/FriendCompareCard.vue'
import WordHabitCard from '@/components/review/WordHabitCard.vue'
import RoleAccordion from '@/components/review/RoleAccordion.vue'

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

// 막대 높이(%) — 세 그룹이 같은 기준을 쓴다 (시안 231:1066 의 px 을 최대값 기준으로 환산)
const compareGroups = [
  { label: '반응', color: 'violet', all: 60, friend: 73 },
  { label: '농담', color: 'mint', all: 30, friend: 52 },
  { label: '답장', color: 'coral', all: 27, friend: 69 },
]

const relationData = {
  friend: { name: '친구', summary: '친구 관계에서 농담이 늘어요' },
  lover: { name: '연인', summary: '연인 관계에서 표현이 풍부해져요' },
  family: { name: '가족', summary: '가족 관계에서는 답장이 느긋해요' },
  coworker: { name: '동료', summary: '동료 관계에서는 말이 간결해져요' },
  etc: { name: '기타', summary: '관계에 따라 말투가 조금씩 달라요' },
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

// 순서가 레이더 꼭짓점 순서다 (12시부터 시계 방향)
const metrics = [
  { key: 'stability', label: '관계 안정성', score: 72 },
  { key: 'energy', label: '성향 에너지', score: 64 },
  { key: 'empathy', label: '공감 반응', score: 81 },
  { key: 'speed', label: '답장 속도', score: 43 },
  { key: 'participation', label: '대화 참여도', score: 68 },
  { key: 'expression', label: '표현 풍부도', score: 75 },
]

const types = ['안정형', '공주형', '천사형', '거북이형', '진행자형', '다채형']
</script>

<template>
  <div class="page">
    <div class="container">
      <ProfileHeader label="종합 관계 프로필 · 완성도 68%" name="홍길동" :meta="profileMeta" />

      <div class="body">
        <AiCommentCard
          title="답장은 진심인 고양이형"
          description="먼저 말을 꺼내는 건 조심스럽지만, 대화를 시작하면 상대의 이야기를 오래 들어주는 편이에요."
        />

        <RelationTabs v-model="activeTab" :tabs="tabs" />

        <SpectrumCard
          :metrics="metrics"
          :types="types"
          summary="공감 반응이 81점으로 가장 높아요"
          to="/spectrum"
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
            :words="isAll ? allWords : relationWords"
            :cloud-width="null"
            :cloud-height="isAll ? 220 : 170"
            summary="“진짜”와 “근데”를 자주 써요"
            to="/word-habit"
          />
        </div>

        <RoleAccordion
          role="조용한 분위기 메이커"
          :description="
            isAll
              ? '종합 관계에서는 대화를 주도하기보다 상대의 감정을 살피고 자연스럽게 분위기를 이어가요.'
              : `${current.name} 관계에서는 조금 더 편하게, 먼저 농담을 던지기도 해요.`
          "
        />
      </div>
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
