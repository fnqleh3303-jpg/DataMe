<!--
  메인(랜딩) 페이지
  기준: prism_design 수정본.html
  헤더/푸터/배경 블롭은 LandingLayout 이 담당한다.

  한 페이지에 세 구역이 있다.
    1. 히어로 — 카피 + CTA
    2. 서비스 흐름 (ServiceFlowSection) — 업로드부터 대화까지 4단계 안내
    3. 대화 분석 (#analyze) — 스크롤을 내리면 나온다
       채팅 업로드는 이 한 곳에서만 한다.
       (예전에는 /upload 전용 페이지가 따로 있었는데 없앴다)

  버튼 흐름
    · "내 프로필 만들기"(히어로 · 헤더) → 아래 분석 구역으로 부드럽게 스크롤
    · "분석 시작하기"
        로그인 안 했으면 → /login 으로 보낸다
          (요청: "로그인을 안했다면 분석하려고 할 때 로그인 화면으로")
        로그인했으면 → 분석은 비동기로 돌린다. 기다리는 화면으로 옮기지 않고
          토스트로 "진행중이에요" 만 알리고 메인 맨 위로 돌아온다.
          진행률은 헤더 알림 드롭다운 맨 위 고정 줄에서 볼 수 있다.
-->
<script setup>
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import ChatUploadSection from '@/components/upload/ChatUploadSection.vue'
import ServiceFlowSection from '@/components/landing/ServiceFlowSection.vue'
import { readChatFiles, requestAnalysis } from '@/api/analysis'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { useToastStore } from '@/stores/toast'
import { scrollToId } from '@/utils/scroll'

const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()
const toast = useToastStore()

// 진행중 카드의 말풍선
const previewMessages = [
  { text: 'ㅋㅋㅋ 진짜? 대박이다', side: 'left', drift: 'drift1-6' },
  { text: '담주에 밥 한번 먹자!', side: 'right', drift: 'drift2-7' },
  { text: '아 오늘 좀 힘들었어 ㅠ', side: 'left', drift: 'drift1-8' },
]

// 말투 태그
const tags = [
  { label: '다정한 말투', tone: 'blue' },
  { label: '리액션 부자', tone: 'green' },
  { label: 'ㅋㅋ 자주 씀', tone: 'red' },
]

// 대화 카드
const chatMessages = [
  { text: '요즘 좀 지쳐 보여, 괜찮아?', side: 'left' },
  { text: '고마워... 요즘 많이 지쳤었어', side: 'right' },
  { text: '힘든 일 있으면 나한테 편하게 말해줘도 돼!', side: 'left' },
]

// 로그인 안 한 사람에게는 버튼 아래에 미리 알려준다 (눌러서야 알게 되지 않도록)
const uploadNote = computed(() =>
  auth.isLoggedIn ? '' : '분석을 시작하려면 로그인이 필요해요. 누르면 로그인 화면으로 이동해요.',
)

function goAnalyze() {
  scrollToId('analyze')
}

async function startAnalysis(payload) {
  if (!auth.isLoggedIn) {
    // 로그인 후 다시 이 화면으로 돌아올 수 있게 어디서 왔는지 남긴다
    router.push({ path: '/login', query: { redirect: '/#analyze' } })
    return
  }

  if (!payload?.files?.length) {
    toast.show('분석할 대화 파일을 먼저 올려주세요.')
    return
  }

  if (!payload.relationId) {
    toast.show('상대와의 관계를 선택해 주세요.')
    return
  }

  try {
    // 대화 원문은 브라우저에서 암호화한 뒤 보낸다. 평문은 서버로 나가지 않는다.
    const text = await readChatFiles(payload.files)
    await requestAnalysis({ text, relationId: payload.relationId })
  } catch (error) {
    toast.show(`분석 요청에 실패했어요. ${error.message}`)
    return
  }

  // TODO: jobId 로 GET /analysis-jobs/{jobId} 를 폴링해 실제 진행률로 바꾼다
  //       (지금은 진행률을 흉내내는 타이머)
  notifications.startAnalysis()

  toast.show('대화 분석이 진행중이에요. 끝나면 알림으로 알려드려요.', { spinner: true })

  // 기다리는 화면 없이 메인 맨 위로 돌아온다
  const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  window.scrollTo({ top: 0, behavior: reduceMotion ? 'auto' : 'smooth' })
}
</script>

<template>
  <div class="landing-page">
    <div class="hero">
      <!-- ── 좌측: 카피 + CTA ───────────────────────── -->
      <div class="hero-left">
        <span class="badge">✦ AI 관계 분석</span>

        <h1 class="headline">나는 사람마다<br />조금씩 다르니까</h1>

        <p class="lead">
          채팅 속 말투와 관계 패턴을 분석해 친구인 나, 연인인 나, 동료인 나를 하나의 프리즘처럼
          보여드려요.
        </p>

        <div class="cta-row">
          <!-- 페이지를 옮기지 않고 아래 분석 구역으로 내려간다 -->
          <button type="button" class="cta cta-primary" @click="goAnalyze">내 프로필 만들기</button>
          <RouterLink to="/analysis-review" class="cta cta-secondary">결과 예시 보기</RouterLink>
        </div>
      </div>

      <!-- ── 우측: 카드 스택 ────────────────────────── -->
      <div class="hero-right">
        <!-- 클론 생성중 카드 -->
        <div class="card card-progress">
          <p class="card-label tracking">지금, 민주의 클론이 만들어지는 중</p>

          <div class="preview-stack">
            <span
              v-for="m in previewMessages"
              :key="m.text"
              class="bubble-sm"
              :class="[m.side, m.drift]"
            >
              {{ m.text }}
            </span>
          </div>

          <!-- 분석중 표시 (스피너: 빙글빙글 돌다가 잠깐 멈추고 반복) -->
          <div class="analyzing">
            <span class="spinner" aria-hidden="true" />
            <span class="analyzing-text">37,204개의 메시지에서 말투 패턴 분석 중…</span>
          </div>

          <!-- AI 요약 박스 -->
          <div class="ai-box">
            <div class="avatar-ring">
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

        <!-- 점 3개 (깜빡임) -->
        <div class="dots" aria-hidden="true">
          <span class="dot" />
          <span class="dot delay-1" />
          <span class="dot delay-2" />
        </div>

        <!-- 대화 카드 -->
        <div class="card card-chat">
          <p class="card-label">민주의 AI · 2분 전</p>
          <div class="chat-stack">
            <span v-for="m in chatMessages" :key="m.text" class="bubble" :class="m.side">
              {{ m.text }}
            </span>
          </div>
        </div>
      </div>
    </div>

    <!-- ── 서비스 흐름 (이렇게 진행돼요) ──────────── -->
    <ServiceFlowSection />

    <!-- ── 아래로 내려가라는 표시 (흐름 설명 아래) ── -->
    <button type="button" class="scroll-hint" aria-label="대화 분석으로 이동" @click="goAnalyze">
      <span class="scroll-hint-text">대화를 올리고 시작하기</span>
      <svg width="18" height="18" viewBox="0 0 18 18" fill="none" aria-hidden="true">
        <path d="M4.5 6.75 L9 11.25 L13.5 6.75" stroke="currentColor" stroke-width="1.6" />
      </svg>
    </button>

    <!-- ── 대화 분석 구역 (스크롤 목표) ───────────── -->
    <section id="analyze" class="analyze">
      <header class="analyze-head">
        <span class="badge">✦ 1단계</span>
        <h2 class="analyze-title">대화를 올리면 분석이 시작돼요</h2>
        <p class="analyze-lead">올린 대화는 프로필을 만드는 데만 쓰이고, 원본은 저장하지 않아요.</p>
      </header>

      <div class="analyze-card">
        <ChatUploadSection :note="uploadNote" always-enabled @start="startAnalysis" />
      </div>
    </section>
  </div>
</template>

<style scoped>
/* ── 레이아웃 ───────────────────────────────────── */
.landing-page {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.hero {
  /* 첫 화면이 꽉 차 보이도록 (헤더 높이만큼 뺀다) */
  min-height: calc(100vh - 96px);
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(360px, 500px);
  gap: 56px;
  align-items: center;
  padding: 24px 80px 24px 64px;
  max-width: 1400px;
  width: 100%;
  box-sizing: border-box;
  margin: 0 auto;
}

/* ── 좌측 ───────────────────────────────────────── */
.badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: var(--dm-white-70);
  border: 1px solid var(--dm-blue-63-30);
  color: var(--dm-blue-63);
  font-size: 13px;
  font-weight: 600;
  padding: 7px 15px;
  border-radius: var(--dm-radius-pill);
  margin-bottom: 26px;
  backdrop-filter: blur(8px);
  white-space: nowrap;
}

.headline {
  font-size: clamp(36px, 4.4vw, 58px);
  line-height: 1.22;
  font-weight: 800;
  letter-spacing: -0.03em;
  margin: 0 0 22px;
  color: var(--dm-violet-15);
}

.lead {
  font-size: 18px;
  line-height: 1.7;
  color: var(--dm-grey-43);
  margin: 0 0 38px;
  max-width: 440px;
}

.cta-row {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
}
.cta {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  white-space: nowrap;
  border: none;
  border-radius: var(--dm-radius-pill);
  font-family: inherit;
  font-size: 16px;
  padding: 15px 30px;
  cursor: pointer;
  transition:
    filter 0.2s,
    background 0.2s;
}
/*
  ⚠️ 예전에는 이 두 버튼만 랜딩 전용 색(--dm-gradient-blue / violet-30)을 써서
     다른 화면 버튼과 달라 보였다. 서비스 공통 색으로 통일했다.
       채운 버튼 → --dm-gradient-brand (다른 화면의 BaseButton gradient 와 같음)
       빈 버튼   → 흰 배경 + 보라 보더 + 호버 시 보라 글자 (앱 화면 ghost 버튼과 같음)
*/
.cta-primary {
  background: var(--dm-gradient-brand);
  color: #fff;
  font-weight: 600;
  box-shadow: 0 10px 26px rgba(107, 77, 166, 0.3);
}
.cta-primary:hover {
  filter: brightness(1.07);
}
.cta-secondary {
  background: var(--dm-surface-white-60);
  color: var(--dm-text-heading);
  border: 1px solid var(--dm-border-violet-45);
  font-weight: 500;
  backdrop-filter: blur(8px);
}
.cta-secondary:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}
.cta:active {
  transform: scale(0.98);
}

/* ── 우측 카드 스택 ─────────────────────────────── */
.hero-right {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  max-width: 440px;
  width: 100%;
  justify-self: center;
}

.card {
  position: relative;
  background: var(--dm-white-62);
  backdrop-filter: blur(16px);
  border: 1px solid var(--dm-white-90);
  border-radius: var(--dm-radius-22);
  box-shadow: var(--dm-shadow-card);
}
.card-progress {
  padding: 22px 24px 20px;
}
.card-chat {
  padding: 20px 22px 22px;
}

.card-label {
  font-size: 12px;
  color: var(--dm-violet-62);
  font-weight: 600;
  margin-bottom: 14px;
}
.card-label.tracking {
  letter-spacing: 0.04em;
}
.card-chat .card-label {
  margin-bottom: 8px;
}

/* 미리보기 말풍선 (둥실둥실 drift) */
.preview-stack {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 16px;
}
.bubble-sm {
  background: var(--dm-white-85);
  border: 1px solid var(--dm-violet-18-8);
  color: var(--dm-grey-57);
  font-size: 13px;
  padding: 7px 13px;
}
.bubble-sm.left {
  align-self: flex-start;
  border-radius: 12px 12px 12px 4px;
}
.bubble-sm.right {
  align-self: flex-end;
  border-radius: 12px 12px 4px 12px;
}
.bubble-sm.drift1-6 {
  animation: drift1 6s ease-in-out infinite;
}
.bubble-sm.drift2-7 {
  animation: drift2 7s ease-in-out infinite;
}
.bubble-sm.drift1-8 {
  animation: drift1 8s ease-in-out infinite;
}
@keyframes drift1 {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-6px);
  }
}
@keyframes drift2 {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(5px);
  }
}

/* 분석중 — 스피너가 두 바퀴 돌고 잠깐 멈췄다가 다시 돈다 */
.analyzing {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.spinner {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  border: 2px solid rgba(124, 102, 217, 0.2);
  border-top-color: var(--dm-blue-63);
  flex-shrink: 0;
  animation: spinRest 2.6s cubic-bezier(0.45, 0.1, 0.3, 1) infinite;
}
@keyframes spinRest {
  0% {
    transform: rotate(0turn);
  }
  /* 70% 지점까지 두 바퀴(감속하며) → 나머지 30% 는 정지 */
  70% {
    transform: rotate(2turn);
  }
  100% {
    transform: rotate(2turn);
  }
}
.analyzing-text {
  font-size: 13px;
  color: var(--dm-blue-63);
  font-weight: 600;
}

/* AI 요약 박스 */
.ai-box {
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--dm-white-75);
  border: 1px solid var(--dm-blue-63-35);
  border-radius: var(--dm-radius-16);
  padding: 13px 16px;
}
/* 아바타 무지개 링 (conic-gradient) */
.avatar-ring {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: conic-gradient(from 0deg, #b9a7f5, #9fe8d2, #ffd9a3, #ffb4a3, #b9a7f5);
  flex-shrink: 0;
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: var(--dm-gradient-avatar);
  font-weight: 800;
  font-size: 15px;
  color: #fff;
}
.ai-info {
  flex: 1;
  min-width: 0;
}
.ai-name {
  font-size: 14px;
  font-weight: 700;
  color: var(--dm-violet-18);
}
.tags {
  display: flex;
  gap: 6px;
  margin-top: 6px;
  flex-wrap: wrap;
}
.tag {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: var(--dm-radius-pill);
  white-space: nowrap;
}
.tag.blue {
  color: var(--dm-blue-63);
  background: var(--dm-blue-81-22);
}
.tag.green {
  color: var(--dm-spring-green-40);
  background: var(--dm-spring-green-77-30);
}
.tag.red {
  color: var(--dm-red-62);
  background: var(--dm-red-82-25);
}
.ai-percent {
  font-size: 12px;
  color: var(--dm-spring-green-40);
  font-weight: 700;
  white-space: nowrap;
}

/* 점 3개 (순차 깜빡임) */
.dots {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  padding: 9px 0;
}
.dot {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--dm-blue-63);
  animation: pulseDot 1.8s ease-in-out infinite;
}
.dot.delay-1 {
  animation-delay: 0.3s;
}
.dot.delay-2 {
  animation-delay: 0.6s;
}
@keyframes pulseDot {
  0%,
  100% {
    opacity: 0.15;
  }
  50% {
    opacity: 0.9;
  }
}

/* 대화 카드 말풍선 */
.chat-stack {
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.bubble {
  font-size: 14px;
  padding: 10px 16px;
}
.bubble.left {
  align-self: flex-start;
  background: var(--dm-white-90);
  border: 1px solid var(--dm-violet-18-8);
  color: var(--dm-violet-24);
  border-radius: 16px 16px 16px 5px;
}
.bubble.right {
  align-self: flex-end;
  background: var(--dm-gradient-blue);
  color: #fff;
  border-radius: 16px 16px 5px 16px;
}

/* ── 아래로 내려가라는 표시 ─────────────────────── */
.scroll-hint {
  align-self: center;
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  /* 서비스 흐름 설명과 충분히 떨어뜨린다 */
  margin-top: 72px;
  margin-bottom: 24px;
  padding: 8px 16px;
  border: none;
  border-radius: var(--dm-radius-pill);
  background: transparent;
  font-family: inherit;
  color: var(--dm-grey-43);
  cursor: pointer;
  transition: color 0.2s;
  animation: nudge 2.4s ease-in-out infinite;
}
.scroll-hint:hover {
  color: var(--dm-brand-purple);
}
.scroll-hint-text {
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
}
@keyframes nudge {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(5px);
  }
}

/* ── 대화 분석 구역 ─────────────────────────────── */
.analyze {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 28px;
  /* 스크롤로 도착했을 때 위가 답답하지 않게 */
  scroll-margin-top: 24px;
  padding: 64px 32px 96px;
}
.analyze-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  text-align: center;
}
/* 히어로의 badge 와 같은 모양이지만 브랜드 색으로 */
.analyze-head .badge {
  margin-bottom: 0;
  border-color: var(--dm-border-violet-45);
  color: var(--dm-brand-purple);
}
.analyze-title {
  font-size: clamp(26px, 3vw, 36px);
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--dm-violet-15);
}
.analyze-lead {
  font-size: 16px;
  line-height: 1.6;
  color: var(--dm-grey-43);
  max-width: 460px;
}

/* 랜딩 카드와 같은 유리 느낌 (배경 블롭 위에 올라가므로) */
.analyze-card {
  display: flex;
  justify-content: center;
  width: 100%;
  max-width: 664px;
  padding: 32px;
  box-sizing: border-box;
  background: var(--dm-white-62);
  backdrop-filter: blur(16px);
  border: 1px solid var(--dm-white-90);
  border-radius: var(--dm-radius-22);
  box-shadow: var(--dm-shadow-card);
}

/* ── 좁은 화면 대응 ─────────────────────────────── */
@media (max-width: 960px) {
  .hero {
    grid-template-columns: 1fr;
    gap: 48px;
    padding: 24px 32px 40px;
    min-height: 0;
  }
  .hero-right {
    justify-self: stretch;
    max-width: 100%;
  }
}
@media (max-width: 640px) {
  .analyze {
    padding: 48px 16px 72px;
  }
  .analyze-card {
    padding: 20px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .scroll-hint {
    animation: none;
  }
}
</style>
