<!--
  로그인 전 메인(랜딩) 페이지
  Figma: 198:1013 "1-1. 로그인 전 메인페이지" 중 hero 영역 (198:1049 ~ 198:1094)
  헤더/푸터/배경 블롭은 LandingLayout 이 담당한다.
-->
<script setup>
import { RouterLink } from 'vue-router'

// 진행중 카드의 말풍선 (Figma 198:1117)
const previewMessages = [
  { text: 'ㅋㅋㅋ 진짜? 대박이다', side: 'left', size: '12.4px' },
  { text: '담주에 밥 한번 먹자!', side: 'right', size: '12.5px' },
  { text: '아 오늘 좀 힘들었어 ㅠ', side: 'left', size: '12.3px' },
]

// 말투 태그 (Figma 198:1160)
const tags = [
  { label: '다정한 말투', tone: 'blue' },
  { label: '리액션 부자', tone: 'green' },
  { label: 'ㅋㅋ 자주 씀', tone: 'red' },
]

// 대화 카드 (Figma 198:1186)
const chatMessages = [
  { text: '요즘 좀 지쳐 보여, 괜찮아?', side: 'left' },
  { text: '고마워... 요즘 많이 지쳤었어', side: 'right' },
  { text: '힘든 일 있으면 나한테 편하게 말해줘도 돼!', side: 'left' },
]
</script>

<template>
  <!-- Figma 198:1049 Margin (좌우 260px) -->
  <div class="hero-margin">
    <!-- Figma 198:1050 Container -->
    <div class="hero">
      <!-- ── 좌측: 카피 + CTA (198:1053) ───────────── -->
      <div class="hero-left">
        <div class="badge">✦ AI 관계 분석</div>

        <h1 class="headline">나는 사람마다<br />조금씩 다르니까</h1>

        <p class="lead">
          채팅 속 말투와 관계 패턴을 분석해 친구인 나, 연인인 나,<br />
          동료인 나를 하나의 프리즘처럼 보여드려요.
        </p>

        <div class="cta-row">
          <RouterLink to="/register" class="cta cta-primary">내 프로필 만들기</RouterLink>
          <button type="button" class="cta cta-secondary">결과 예시 보기</button>
        </div>
      </div>

      <!-- ── 우측: 카드 스택 (198:1094) ────────────── -->
      <div class="hero-right">
        <!-- 점 3개 (198:1095) -->
        <div class="dots" aria-hidden="true">
          <span class="dot dot-1" />
          <span class="dot dot-2" />
          <span class="dot dot-3" />
        </div>

        <!-- 클론 생성중 카드 (198:1104) -->
        <div class="card card-progress">
          <p class="card-label tracking">지금, 민주의 클론이 만들어지는 중</p>

          <div class="preview-stack">
            <div
              v-for="(m, i) in previewMessages"
              :key="m.text"
              class="preview-row"
              :class="[m.side, { overlap: i < previewMessages.length - 1, spaced: i === 1 }]"
            >
              <span class="bubble-sm" :class="m.side" :style="{ fontSize: m.size }">
                {{ m.text }}
              </span>
            </div>
          </div>

          <!-- 분석중 표시 (198:1139) -->
          <div class="analyzing">
            <span class="ring" aria-hidden="true" />
            <span class="analyzing-text">37,204개의 메시지에서 말투 패턴 분석 중…</span>
          </div>

          <!-- AI 요약 박스 (198:1144) -->
          <div class="ai-box">
            <div class="avatar-wrap">
              <div class="avatar">민</div>
            </div>
            <div class="ai-info">
              <p class="ai-name">민주의 AI</p>
              <div class="tags">
                <span v-for="t in tags" :key="t.label" class="tag" :class="t.tone">
                  {{ t.label }}
                </span>
              </div>
            </div>
            <span class="ai-percent">92% 완성</span>
          </div>
        </div>

        <!-- 대화 카드 (198:1181) -->
        <div class="card card-chat">
          <p class="card-label">민주의 AI · 2분 전</p>
          <div class="chat-stack">
            <div v-for="m in chatMessages" :key="m.text" class="chat-row" :class="m.side">
              <span class="bubble" :class="m.side">{{ m.text }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* ── 레이아웃 (198:1049 / 198:1050) ─────────────── */
.hero-margin {
  display: flex;
  flex-direction: column;
  padding: 0 260px;
  width: 100%;
}
.hero {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 86px;
  max-width: var(--dm-container-max);
  width: 100%;
  padding: 152.8px 110px 200.81px 64px;
}

/* ── 좌측 (198:1053) ───────────────────────────── */
.hero-left {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 20.8px;
  width: 700px;
}

/* 배지 (198:1055) */
.badge {
  padding: 8px 16px 9px;
  /* Figma stroke 는 inside(크기에 영향 없음)라 border 대신 inset shadow 사용 */
  box-shadow: inset 0 0 0 1px var(--dm-blue-63-30);
  border-radius: var(--dm-radius-pill);
  background: var(--dm-white-70);
  backdrop-filter: blur(4px);
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-blue-63);
  white-space: nowrap;
}

/* 헤드라인 (198:1067 / 198:1068) */
.headline {
  margin: 0;
  padding: 4.075px 0 0.625px;
  width: 100%;
  font-size: 53.9px;
  font-weight: 400;
  line-height: 70.76px;
  letter-spacing: -1.74px;
  color: var(--dm-violet-15);
}

/* 설명 (198:1074) */
.lead {
  width: 440px;
  max-width: 440px;
  font-size: 16.9px;
  line-height: 30.6px;
  color: var(--dm-grey-43);
}

/* CTA (198:1079) */
.cta-row {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  column-gap: 14px;
  row-gap: 0;
  padding-top: 17.2px;
  width: 100%;
}
.cta {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: var(--dm-radius-pill);
  font-size: 15.4px;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  cursor: pointer;
}
/* 198:1081 */
.cta-primary {
  padding: 16px 30px;
  background: var(--dm-gradient-blue);
  color: #fff;
  filter: drop-shadow(0 10px 13px rgba(124, 102, 217, 0.3));
}
/* 198:1086 */
.cta-secondary {
  padding: 16px 31px;
  background: var(--dm-white-75);
  box-shadow: inset 0 0 0 1px var(--dm-violet-18-14);
  backdrop-filter: blur(4px);
  color: var(--dm-violet-30);
}

/* ── 우측 카드 스택 (198:1094) ─────────────────── */
.hero-right {
  position: relative;
  width: 440px;
  max-width: 440px;
  height: 545px;
  flex-shrink: 0;
}

/* 점 3개 (198:1095) */
.dots {
  position: absolute;
  top: 309px;
  left: 0;
  right: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  padding: 9px 0;
}
.dot {
  width: 4px;
  height: 4px;
  border-radius: 2px;
  background: var(--dm-blue-63);
}
.dot-1 {
  opacity: 0.155;
}
.dot-2 {
  opacity: 0.386;
}
.dot-3 {
  opacity: 0.78;
}

/* 카드 공통 (198:1104 / 198:1181) */
.card {
  position: absolute;
  left: 0;
  right: 0;
  display: flex;
  flex-direction: column;
  border-radius: var(--dm-radius-22);
  background: var(--dm-white-62);
  /* 드롭섀도우 + inside stroke */
  box-shadow:
    var(--dm-shadow-card),
    inset 0 0 0 1px var(--dm-white-90);
  backdrop-filter: blur(8px);
}
.card-progress {
  top: 0;
  gap: 11.8px;
  padding: 23px 25px 21px;
}
.card-chat {
  top: 349px;
  gap: 8px;
  padding: 21px 23px 23px;
}

.card-label {
  width: 100%;
  font-size: 11.1px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
}
.card-label.tracking {
  letter-spacing: 0.48px;
}
.card-chat .card-label {
  font-size: 11.3px;
}

/* 미리보기 말풍선 (198:1117) */
.preview-stack {
  display: flex;
  flex-direction: column;
  padding-bottom: 4.78px;
  width: 100%;
}
.preview-row {
  display: flex;
  flex-direction: column;
  width: 100%;
}
.preview-row.left {
  align-items: flex-start;
}
.preview-row.right {
  align-items: flex-end;
}
/* Figma 의 mb: -3.7px (말풍선이 살짝 겹침) */
.preview-row.overlap {
  margin-bottom: -3.7px;
}
.preview-row.spaced {
  padding-top: 16.81px;
}
.bubble-sm {
  padding: 8px 14px;
  background: var(--dm-white-85);
  box-shadow: inset 0 0 0 1px var(--dm-violet-18-8);
  line-height: var(--dm-lh-tight);
  color: var(--dm-grey-57);
  white-space: nowrap;
}
.bubble-sm.left {
  border-radius: 12px 12px 12px 4px;
}
.bubble-sm.right {
  border-radius: 12px 12px 4px 12px;
}

/* 분석중 (198:1139) */
.analyzing {
  position: relative;
  width: 100%;
  height: 32.2px;
}
.ring {
  position: absolute;
  left: -3.17px;
  top: calc(50% + 2.1px);
  width: 28px;
  height: 28px;
  border: 2px solid var(--dm-blue-63);
  border-radius: 14px;
  transform: translateY(-50%) rotate(-15.13deg);
}
.analyzing-text {
  position: absolute;
  left: 40px;
  top: calc(50% + 2.1px);
  transform: translateY(-50%);
  font-size: 12.4px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-blue-63);
  white-space: nowrap;
}

/* AI 요약 박스 (198:1144) */
.ai-box {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 18.2px 17px 14px;
  background: var(--dm-white-75);
  box-shadow: inset 0 0 0 1px var(--dm-blue-63-35);
  border-radius: var(--dm-radius-16);
}
.avatar-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: var(--dm-radius-22);
  flex-shrink: 0;
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 19px;
  background: var(--dm-gradient-avatar);
  font-size: 15px;
  line-height: var(--dm-lh-tight);
  color: #fff;
}
.ai-info {
  display: flex;
  flex: 1 0 0;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}
.ai-name {
  width: 100%;
  font-size: 13.3px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-18);
}
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 0 6px;
  height: 19px;
  width: 100%;
}
.tag {
  display: flex;
  align-items: center;
  height: 100%;
  padding: 3px 9px;
  border-radius: var(--dm-radius-pill);
  font-size: 10.7px;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.tag.blue {
  background: var(--dm-blue-81-22);
  color: var(--dm-blue-63);
}
.tag.green {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.tag.red {
  background: var(--dm-red-82-25);
  color: var(--dm-red-62);
}
.ai-percent {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-spring-green-40);
  white-space: nowrap;
  flex-shrink: 0;
}

/* 대화 카드 말풍선 (198:1186) */
.chat-stack {
  display: flex;
  flex-direction: column;
  gap: 9px;
  width: 100%;
}
.chat-row {
  display: flex;
  flex-direction: column;
  width: 100%;
}
.chat-row.left {
  align-items: flex-start;
}
.chat-row.right {
  align-items: flex-end;
}
.bubble {
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.bubble.left {
  padding: 11px 17px;
  background: var(--dm-white-90);
  box-shadow: inset 0 0 0 1px var(--dm-violet-18-8);
  border-radius: 16px 16px 16px 5px;
  font-size: 13.2px;
  color: var(--dm-violet-24);
}
.bubble.right {
  padding: 10px 16px;
  background: var(--dm-gradient-blue);
  border-radius: 16px 16px 5px 16px;
  font-size: 13.3px;
  color: #fff;
}

/* ── 좁은 화면 대응 (Figma 는 1920px 고정) ─────── */
@media (max-width: 1500px) {
  .hero-margin {
    padding: 0 32px;
  }
  .hero {
    padding: 120px 32px 160px;
  }
}
@media (max-width: 1100px) {
  .hero {
    flex-direction: column;
    align-items: flex-start;
    gap: 56px;
  }
  .hero-left {
    width: 100%;
  }
  .headline {
    font-size: 40px;
    line-height: 52px;
    letter-spacing: -1.2px;
  }
  .lead {
    width: 100%;
    max-width: 100%;
  }
  .bubble,
  .bubble-sm,
  .analyzing-text {
    white-space: normal;
  }
}
@media (max-width: 520px) {
  .hero-right {
    width: 100%;
    height: auto;
  }
  .card,
  .dots {
    position: static;
  }
  .card-chat {
    margin-top: 16px;
  }
  .dots {
    display: none;
  }
}
</style>
