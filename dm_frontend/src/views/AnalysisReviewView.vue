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
        />

        <div class="two-col">
          <FriendCompareCard />
          <WordHabitCard />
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
