<!--
  ServiceFlowSection = 랜딩의 "이렇게 진행돼요" 구역
  히어로(서비스 설명)와 대화 분석 구역 사이에 들어간다.

  참고 시안(서비스 흐름 섹션.dc.html 의 1a안)을 서비스 토큰 기준으로 옮겼다.
  카드 4장(업로드 → 분석 → AI 생성 → 대화)이 화살표로 이어지고,
  카드에 마우스를 올리면 살짝 떠오른다.
-->
<script setup>
// 아이콘은 스텝마다 달라서 svg 를 통째로 데이터에 두지 않고 template 에 그린다
const steps = [
  {
    n: 1,
    tone: 'violet',
    title: '대화 업로드',
    desc: '카카오톡, 인스타그램 DM 등 다양한 SNS의 대화를 올려요.',
  },
  {
    n: 2,
    tone: 'blue',
    title: 'AI 분석',
    desc: '말투와 관계 패턴을 AI가 꼼꼼하게 분석해요.',
  },
  {
    n: 3,
    tone: 'mint',
    title: '나를 닮은 AI 생성',
    desc: '분석 결과를 바탕으로 나를 닮은 AI가 만들어져요.',
  },
  {
    n: 4,
    tone: 'coral',
    title: '결과 확인 · 대화',
    desc: '결과를 확인하고 다른 사람들의 AI와 대화를 나눠요.',
  },
]
</script>

<template>
  <section class="flow" aria-label="서비스 진행 순서">
    <header class="flow-head">
      <span class="badge">✦ 이렇게 진행돼요</span>
      <h2 class="flow-title">대화가 나를 닮은 AI가 되기까지</h2>
      <p class="flow-lead">복잡한 과정은 없어요. 대화를 올리면 나머지는 AI가 알아서 해요.</p>
    </header>

    <div class="flow-row">
      <template v-for="(s, i) in steps" :key="s.n">
        <!-- 카드 사이 화살표 (카드보다 먼저 그려서 v-for 안에서 앞에 끼운다) -->
        <div v-if="i > 0" class="arrow" aria-hidden="true">
          <svg
            width="20"
            height="20"
            viewBox="0 0 20 20"
            fill="none"
            :style="{ animationDelay: `${i * 0.3}s` }"
          >
            <path
              d="M6 4 L13 10 L6 16"
              stroke="rgba(107, 77, 166, 0.45)"
              stroke-width="1.8"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
          </svg>
        </div>

        <div class="step-card">
          <div class="step-top">
            <span class="icon-circle" :class="s.tone">
              <!-- 업로드 -->
              <svg v-if="s.n === 1" width="22" height="22" viewBox="0 0 24 24" fill="none">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
                <path d="M17 8l-5-5-5 5" />
                <path d="M12 3v12" />
              </svg>
              <!-- 분석 (조준경) -->
              <svg v-else-if="s.n === 2" width="22" height="22" viewBox="0 0 24 24" fill="none">
                <path d="M12 3v3" />
                <path d="M12 18v3" />
                <path d="M3 12h3" />
                <path d="M18 12h3" />
                <circle cx="12" cy="12" r="5" />
                <circle cx="12" cy="12" r="1.5" fill="currentColor" stroke="none" />
              </svg>
              <!-- AI 생성 (사람 + 반짝) -->
              <svg v-else-if="s.n === 3" width="22" height="22" viewBox="0 0 24 24" fill="none">
                <circle cx="12" cy="8" r="4" />
                <path d="M5 21c0-3.9 3.1-7 7-7s7 3.1 7 7" />
                <path
                  d="M19 3l.6 1.4L21 5l-1.4.6L19 7l-.6-1.4L17 5l1.4-.6L19 3z"
                  fill="currentColor"
                  stroke="none"
                />
              </svg>
              <!-- 대화 (말풍선) -->
              <svg v-else width="22" height="22" viewBox="0 0 24 24" fill="none">
                <path
                  d="M21 11.5a8.38 8.38 0 0 1-8.5 8.3 8.6 8.6 0 0 1-3.5-.7L3 21l1.9-5.7a8.3 8.3 0 0 1-.9-3.8A8.38 8.38 0 0 1 12.5 3a8.38 8.38 0 0 1 8.5 8.5z"
                />
              </svg>
            </span>
            <span class="step-no">STEP {{ s.n }}</span>
          </div>
          <p class="step-title">{{ s.title }}</p>
          <p class="step-desc">{{ s.desc }}</p>
        </div>
      </template>
    </div>
  </section>
</template>

<style scoped>
.flow {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 44px;
  width: 100%;
  max-width: 1240px;
  margin: 0 auto;
  /* 위는 히어로에 바짝 붙이고, 아래 간격은 시작하기 버튼(margin-top)이 만든다 */
  padding: 8px 48px 0;
  box-sizing: border-box;
}

.flow-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  text-align: center;
}
/* 분석 구역의 badge 와 같은 모양 (브랜드 보라) */
.badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: var(--dm-white-70);
  border: 1px solid var(--dm-border-violet-45);
  color: var(--dm-brand-purple);
  font-size: 13px;
  font-weight: 600;
  padding: 7px 15px;
  border-radius: var(--dm-radius-pill);
  backdrop-filter: blur(8px);
  white-space: nowrap;
}
.flow-title {
  font-size: clamp(26px, 3vw, 36px);
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--dm-violet-15);
}
.flow-lead {
  font-size: 16px;
  line-height: 1.6;
  color: var(--dm-grey-43);
  max-width: 460px;
}

.flow-row {
  display: flex;
  align-items: stretch;
  width: 100%;
}

/* 스텝 카드 — 랜딩의 유리 카드와 같은 톤, 호버 시 살짝 떠오른다 */
.step-card {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 26px 24px 28px;
  background: var(--dm-white-62);
  backdrop-filter: blur(16px);
  border: 1px solid var(--dm-white-90);
  border-radius: var(--dm-radius-22);
  box-shadow: 0 10px 26px rgba(107, 77, 166, 0.1);
  transition:
    transform 0.25s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.25s ease;
}
.step-card:hover {
  transform: translateY(-8px);
  box-shadow: 0 18px 36px rgba(107, 77, 166, 0.18);
}

.step-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.icon-circle {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 50%;
}
.icon-circle svg {
  stroke: currentColor;
  stroke-width: 1.6;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.icon-circle.violet {
  color: var(--dm-brand-purple);
  background: rgba(184, 166, 232, 0.2);
}
.icon-circle.blue {
  color: var(--dm-blue-63);
  background: var(--dm-blue-81-22);
}
.icon-circle.mint {
  color: var(--dm-spring-green-40);
  background: var(--dm-spring-green-77-30);
}
.icon-circle.coral {
  color: var(--dm-red-62);
  background: var(--dm-red-82-25);
}

.step-no {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: rgba(111, 101, 139, 0.6);
}
.step-title {
  font-size: 17px;
  font-weight: 700;
  color: var(--dm-text-heading);
}
.step-desc {
  font-size: 14px;
  line-height: 1.6;
  color: var(--dm-text-muted);
}

/* 카드 사이 화살표 — 좌우로 살짝 움직인다 (카드 간격도 이 패딩이 만든다) */
.arrow {
  display: flex;
  align-items: center;
  padding: 0 22px;
  flex-shrink: 0;
}
.arrow svg {
  animation: nudgeX 2.4s ease-in-out infinite;
}
@keyframes nudgeX {
  0%,
  100% {
    transform: translateX(0);
  }
  50% {
    transform: translateX(4px);
  }
}

/* 좁은 화면 — 화살표를 접고 2열 → 1열 */
@media (max-width: 960px) {
  .flow {
    padding: 8px 32px 0;
  }
  .flow-row {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 16px;
  }
  .arrow {
    display: none;
  }
}
@media (max-width: 560px) {
  .flow-row {
    grid-template-columns: 1fr;
  }
}

@media (prefers-reduced-motion: reduce) {
  .arrow svg {
    animation: none;
  }
  .step-card,
  .step-card:hover {
    transform: none;
  }
}
</style>
