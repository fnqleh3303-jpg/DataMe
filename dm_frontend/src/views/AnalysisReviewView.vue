<!--
  AnalysisReviewView = 채팅 분석 → 사용자 검토 페이지 ('/analysis-review')
  Figma: DataMe — Full App / node 226-671 (4-3)
  분석 완료 화면의 "결과 확인하기" 를 누르면 여기로 온다.

  ⚠️ 시안 값이 전부 1.15배로 확대돼 있어 ÷1.15 한 값으로 옮겼다.
     (본문 1122.4 → 976, Friend 카드 561.2 → 488, gap 13.8 → 12)
     그래서 컨테이너 폭이 1024px 이다. 로그인 화면(600px)보다 넓은 건
     이 화면이 카드 2단 구성의 대시보드라 좁히면 내용이 뭉개지기 때문이다.

  ⚠️ 아래 값은 전부 더미다. 백엔드가 붙으면 이 객체들만 API 응답으로 바꾸면 된다.
-->
<script setup>
import BaseButton from '@/components/common/BaseButton.vue'
import DiscoveryCard from '@/components/review/DiscoveryCard.vue'
import RoleAccordion from '@/components/review/RoleAccordion.vue'
import EvidenceCard from '@/components/review/EvidenceCard.vue'
import SpectrumCard from '@/components/review/SpectrumCard.vue'
import FriendCompareCard from '@/components/review/FriendCompareCard.vue'
import WordHabitCard from '@/components/review/WordHabitCard.vue'

const profile = {
  title: '친구들 사이에서의 나',
  meta: '대화 12,480개 · 2026.07.20 업데이트',
}

const headline = '당신은 말하는 사람보다 말하게 만드는 사람에 가까워요.'
const role = '조용한 분위기 메이커'

const evidenceRows = [
  { label: '분석 친구', value: '3명' },
  { label: '분석 메시지', value: '18,420개' },
  { label: '대화 점유율', value: '평균보다 1.2배 높음' },
  { label: '확신 수준', value: '높음' },
]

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

// all / friend 는 막대 높이(%), color 는 --dm-brand-* 토큰 이름
const compareGroups = [
  { label: '반응', color: 'violet', all: 34.7, friend: 48.6 },
  { label: '농담', color: 'mint', all: 27.8, friend: 62.5 },
  { label: '답장', color: 'coral', all: 43.1, friend: 51.4 },
]

// x / y 는 구름 상자 기준 단어 중심 위치(%), size 는 글자 크기(px)
const habitWords = [
  { text: '근데', count: 1240, size: 30, x: 61.9, y: 22.8, bold: true },
  { text: '진짜', count: 986, size: 24, x: 23.9, y: 49.3, bold: true },
  { text: '약간', count: 754, size: 18, x: 80, y: 57.8, bold: true },
  { text: '아니', count: 621, size: 16, x: 19.9, y: 18.2, bold: true },
  { text: 'ㅋㅋ', count: 543, size: 15, x: 55, y: 81.5, bold: true },
  { text: '오늘', count: 305, size: 12, x: 9.9, y: 82.3, bold: false },
  { text: '그냥', count: 280, size: 11, x: 85, y: 17.4, bold: false },
]

function openProfile() {
  // TODO: 5-1. 내 프로필 화면이 만들어지면 그곳으로 이동
}
</script>

<template>
  <div class="page">
    <div class="container">
      <header class="profile-header">
        <p class="profile-title">{{ profile.title }}</p>
        <p class="profile-meta">{{ profile.meta }}</p>
      </header>

      <div class="body">
        <DiscoveryCard :headline="headline" />
        <RoleAccordion :role="role" />
        <EvidenceCard :rows="evidenceRows" />
        <SpectrumCard
          :metrics="metrics"
          :types="types"
          summary="공감 반응이 81점으로 가장 높아요"
          foot="상세 화면과 동일한 6가지 대화 축"
          to="/spectrum"
        />

        <div class="two-col">
          <FriendCompareCard
            :groups="compareGroups"
            summary="친구 관계에서 농담이 늘어요"
            foot="종합 프로필과 차이 보기"
            to="/friend-me"
          />
          <WordHabitCard
            :words="habitWords"
            summary="“진짜”와 “근데”를 자주 써요"
            foot="크기와 굵기는 사용 빈도를 나타내요"
            to="/word-habit"
          />
        </div>

        <BaseButton class="profile-btn" variant="gradient" size="lg" block @click="openProfile">
          내 프로필 보기
        </BaseButton>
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

/* 시안 Inner 1177.6 ÷ 1.15 = 1024 */
.container {
  width: min(1024px, 100% - 48px);
}

.profile-header {
  display: flex;
  flex-direction: column;
  gap: 2px;
  height: 100px;
  padding: 20px 24px;
  justify-content: center;
  border-bottom: 1px solid var(--dm-border-grey);
}
.profile-title {
  font-size: 24px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.profile-meta {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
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
  gap: 12px;
}

.profile-btn {
  margin-top: 8px;
}

@media (max-width: 1000px) {
  /* 카드 2단이 좁아지면 위아래로 쌓는다 */
  .two-col {
    flex-direction: column;
  }
}

@media (max-width: 640px) {
  .body,
  .profile-header {
    padding-inline: 0;
  }
}
</style>
