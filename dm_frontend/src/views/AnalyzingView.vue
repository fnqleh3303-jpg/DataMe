<!--
  AnalyzingView = 분석 진행 중 페이지 ('/analyzing')
  Figma: DataMe — Full App / node 224-641 (4-1. 분석 진행 중)

  ⚠️ 시안의 이 영역은 1.4배로 확대된 상태(배지 44.8px, 제목 21px)라
     그대로 옮기면 요소가 과하게 커 보인다.
     로그인/회원가입 화면과 같은 스케일(600px 컬럼 + md 사이즈)로 맞췄다.

  ⚠️ 아직 진행 상태는 고정값이다. 실제 분석이 붙으면 steps 를
     서버 응답이나 스토어에서 받아오도록 바꾸면 된다.
-->
<script setup>
import iconCheck from '@/assets/icons/check.svg'
import iconStepCurrent from '@/assets/icons/step-current.svg'

// done: 완료된 단계(체크) / false 면 현재 진행 중인 단계
const steps = [
  { title: '파일 확인', done: true },
  { title: '대화 정리', done: true },
  { title: '관계 패턴 분석', done: true },
  { title: '프로필 생성', desc: '나만의 디지털 프로필을 만들고 있어요', done: false },
]
</script>

<template>
  <div class="page">
    <div class="column">
      <ol class="steps">
        <li v-for="step in steps" :key="step.title" class="step">
          <span class="badge" :class="{ done: step.done }">
            <img v-if="step.done" :src="iconCheck" alt="완료" class="check" />
            <img v-else :src="iconStepCurrent" alt="진행 중" class="current" />
          </span>

          <div class="text">
            <p class="step-title">{{ step.title }}</p>
            <p v-if="step.desc" class="step-desc">{{ step.desc }}</p>
          </div>
        </li>
      </ol>

      <p class="note">화면을 닫아도 분석은 계속돼요. 완료되면 알려드릴게요.</p>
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
  width: 600px;
  max-width: 100%;
}

.steps {
  display: flex;
  flex-direction: column;
  gap: 24px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.step {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

/* 완료 단계: 그라데이션 원 안에 흰 체크 */
.badge {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 18px;
}
.badge.done {
  background: var(--dm-gradient-step);
}
.check {
  display: block;
  width: 16px;
  height: 16px;
}
/* 진행 중 단계: 배지 전체가 하나의 이미지(테두리 원 + 그라데이션 점) */
.current {
  display: block;
  width: 36px;
  height: 36px;
}

.text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4.8px;
  /* 첫 줄 글자를 배지 가운데에 맞춘다 (36 - 16.8×1.2) / 2 */
  padding-top: 8px;
}

.step-title {
  font-size: 16.8px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.step-desc {
  font-size: 15.6px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.note {
  margin-top: 40px;
  padding: 19.2px;
  /* 테두리를 안쪽에 그려 박스 높이가 늘어나지 않게 한다 */
  box-shadow: inset 0 0 0 1.2px var(--dm-border-violet-40);
  border-radius: var(--dm-radius-lg);
  background: var(--dm-surface-violet-14);
  font-size: 15.6px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

@media (max-width: 640px) {
  .column {
    padding: 0 20px;
  }
}
</style>
