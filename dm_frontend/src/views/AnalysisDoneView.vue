<!--
  AnalysisDoneView = 분석 완료 페이지 ('/analysis-done')
  Figma: DataMe — Full App / node 224-703 (4-2. 분석 완료)

  ⚠️ 시안의 이 영역은 1.4배로 확대된 상태(원 89.6px, 제목 33.6px, 버튼 78.4px)라
     그대로 옮기면 요소가 과하게 커 보인다.
     진행 중 화면과 마찬가지로 로그인 화면과 같은 스케일(600px 컬럼)로 맞췄다.

  ⚠️ 관계·메시지 수는 아직 더미다. 실제로는 업로드/분석 결과에서 받아온다.
-->
<script setup>
import { useRouter } from 'vue-router'
import BaseButton from '@/components/common/BaseButton.vue'
import iconCheck from '@/assets/icons/check-lg.svg'

// TODO: 분석 결과에서 받아오기 (스토어 또는 API 응답)
const result = {
  relation: '친구',
  messageCount: '12,480',
}

const router = useRouter()

function openResult() {
  // TODO: 프로필 화면(5-1. 내 프로필)이 만들어지면 그곳으로 이동
  router.push('/upload')
}
</script>

<template>
  <div class="page">
    <div class="column">
      <!-- 완료 표시: 그라데이션 원 + 흰 체크 -->
      <span class="circle">
        <img :src="iconCheck" alt="" class="check" />
      </span>

      <h1 class="title">분석이 완료됐어요</h1>

      <p class="desc">
        {{ result.relation }} 대화 {{ result.messageCount }}개를 분석해 디지털 프로필을 만들었어요.
      </p>

      <BaseButton class="result-btn" variant="gradient" size="lg" block @click="openResult">
        결과 확인하기
      </BaseButton>
    </div>
  </div>
</template>

<style scoped>
/* 헤더를 뺀 영역 안에서 상하·좌우 중앙 정렬 */
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
}

/* 로그인 화면(206:604)과 동일한 폭 */
.column {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 600px;
  max-width: 100%;
}

.circle {
  display: grid;
  place-items: center;
  width: 64px;
  height: 64px;
  border-radius: 32px;
  /* 완료된 단계 배지와 같은 그라데이션 (보라 → 민트) */
  background: var(--dm-gradient-step);
}
.check {
  display: block;
  width: 28px;
  height: 28px;
}

.title {
  margin-top: 24px;
  font-size: 33px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
}

.desc {
  margin-top: 12px;
  font-size: 18px;
  /* 시안의 넉넉한 줄간격 (33.6 / 21 = 1.6) */
  line-height: 1.6;
  color: var(--dm-text-muted);
  text-align: center;
}

.result-btn {
  margin-top: 32px;
}

@media (max-width: 640px) {
  .column {
    padding: 0 20px;
  }
}
</style>
