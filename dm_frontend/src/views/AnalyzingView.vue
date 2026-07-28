<!--
  AnalyzingView = 분석 진행 중 페이지 ('/analyzing')
  Figma: DataMe — Full App / node 224-641 (4-1. 분석 진행 중)

  ⚠️ 시안의 이 영역은 1.4배로 확대된 상태(배지 44.8px, 제목 21px)라
     그대로 옮기면 요소가 과하게 커 보인다.
     로그인/회원가입 화면과 같은 스케일(600px 컬럼)로 맞췄다.

  ⚠️ 진행 상태는 임시로 타이머로 흉내낸다.
     0.7초마다 한 단계씩 체크되고, 3초 뒤 분석 완료 화면으로 넘어간다.
     나중에 백엔드가 "분석 끝났다"고 알려주면(폴링 / SSE / 웹소켓)
     onMounted 안의 타이머를 그 구독으로 갈아끼우면 된다.
     → doneCount 를 서버가 알려주는 진행 단계로 바꾸고,
       완료 신호를 받았을 때 router.push 하면 화면은 그대로 동작한다.
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import iconCheck from '@/assets/icons/check.svg'
import iconStepCurrent from '@/assets/icons/step-current.svg'

// 한 단계가 체크되는 간격 / 완료 화면으로 넘어가는 시점
const STEP_INTERVAL_MS = 700
const TOTAL_MS = 3000

const steps = [
  { title: '파일 확인' },
  { title: '대화 정리' },
  { title: '관계 패턴 분석' },
  { title: '프로필 생성', desc: '나만의 디지털 프로필을 만들고 있어요' },
]

// 지금까지 완료된 단계 수 (0 이면 아무것도 체크되지 않은 상태)
const doneCount = ref(0)

// 단계별 상태: 완료 → 진행 중 → 아직 시작 안 함
const stepStates = computed(() =>
  steps.map((step, index) => ({
    ...step,
    state: index < doneCount.value ? 'done' : index === doneCount.value ? 'current' : 'pending',
  })),
)

const router = useRouter()

let stepTimer = null
let doneTimer = null

onMounted(() => {
  stepTimer = setInterval(() => {
    if (doneCount.value >= steps.length) {
      clearInterval(stepTimer)
      return
    }
    doneCount.value += 1
  }, STEP_INTERVAL_MS)

  doneTimer = setTimeout(() => router.push('/analysis-done'), TOTAL_MS)
})

// 화면을 떠난 뒤에 타이머가 남아 엉뚱하게 이동하지 않도록 반드시 정리한다
onBeforeUnmount(() => {
  clearInterval(stepTimer)
  clearTimeout(doneTimer)
})
</script>

<template>
  <div class="page">
    <div class="column">
      <ol class="steps">
        <li v-for="step in stepStates" :key="step.title" class="step" :class="step.state">
          <span class="badge">
            <img v-if="step.state === 'done'" :src="iconCheck" alt="완료" class="check" />
            <img
              v-else
              :src="iconStepCurrent"
              :alt="step.state === 'current' ? '진행 중' : '대기 중'"
              class="ring"
            />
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

.badge {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 18px;
  transition: background 0.3s;
}
/* 완료 단계: 그라데이션 원 안에 흰 체크 */
.step.done .badge {
  background: var(--dm-gradient-step);
}

.check {
  display: block;
  width: 16px;
  height: 16px;
}
/*
  진행 중 · 대기 단계: 배지 전체가 하나의 이미지(테두리 원 + 그라데이션 점)
  클래스 이름은 상태 클래스(current / pending / done)와 겹치지 않게 둔다.
  겹치면 <li class="step current"> 에도 이 크기가 적용돼 단계 전체가 36px 로 찌그러진다.
*/
.ring {
  display: block;
  width: 36px;
  height: 36px;
  transition: opacity 0.3s;
}
/*
  아직 시작하지 않은 단계.
  시안에는 이 상태가 없어서(완료 3개 + 진행 중 1개만 있음),
  진행 중 배지를 흐리게 재사용해 "차례가 오지 않았음"을 나타낸다.
*/
.step.pending .ring {
  opacity: 0.45;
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
  transition: color 0.3s;
}
/* 아직 시작하지 않은 단계는 제목도 흐리게 (시안에 없는 상태) */
.step.pending .step-title {
  color: var(--dm-text-muted);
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
