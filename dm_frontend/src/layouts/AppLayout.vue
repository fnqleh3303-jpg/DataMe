<!--
  AppLayout = 로그인 후 서비스 화면이 공유하는 뼈대
  Figma: 219:615 (Top Nav)

  DefaultLayout(로그인·회원가입: 간단한 헤더 + 푸터)과 달리
  전체 메뉴가 있는 AppHeader 를 쓰고 푸터는 없다. (디자인에 푸터가 없음)

  배경은 메인(랜딩)과 같은 색을 쓰고, 양옆 여백에 랜딩처럼 물감이 퍼지는
  블롭을 깐다. 어느 화면인지에 따라 물감의 색·위치가 달라진다.
  (내 AI / 내 프로필 / 팔로우 / 내 채팅 — 경로 앞부분으로 고른다)

  라우트에 meta: { layout: 'app' } 를 주면 App.vue 가 이 레이아웃을 씌운다.
-->
<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from '@/components/layout/AppHeader.vue'

// 랜딩과 같은 물감 3색 (LandingLayout 의 블롭 색)
const paint = {
  violet: ['rgba(185, 167, 245, 0.4)', 'rgba(185, 167, 245, 0)'],
  mint: ['rgba(159, 232, 210, 0.45)', 'rgba(159, 232, 210, 0)'],
  coral: ['rgba(255, 180, 163, 0.35)', 'rgba(255, 180, 163, 0)'],
}

// 블롭 하나 = 색 + 크기 + 위치 + 흔들리는 주기/시차
function blob(color, size, pos, duration, delay = 0) {
  const [from, to] = paint[color]
  return {
    ...pos,
    width: `${size}px`,
    height: `${size}px`,
    background: `radial-gradient(circle, ${from}, ${to} 65%)`,
    animationDuration: `${duration}s`,
    animationDelay: `${delay}s`,
  }
}

// 화면마다 물감 배치를 다르게 (경로 앞부분 → 배치)
const variants = {
  // 내 AI — 보라가 왼쪽 위에서 크게, 민트가 오른쪽 아래
  '/chat': [
    blob('violet', 520, { top: '-160px', left: '-140px' }, 13),
    blob('mint', 420, { bottom: '-120px', right: '-100px' }, 15, 1),
    blob('coral', 300, { top: '32%', right: '-130px' }, 17, 2),
  ],
  // 내 프로필 — 민트가 오른쪽 위, 코랄이 왼쪽 아래
  '/profile': [
    blob('mint', 520, { top: '-140px', right: '-120px' }, 14),
    blob('coral', 460, { bottom: '-140px', left: '-120px' }, 16, 1.5),
    blob('violet', 340, { top: '42%', left: '-150px' }, 18, 3),
  ],
  // 팔로우 — 코랄이 왼쪽 위, 보라가 오른쪽 가운데
  '/friends': [
    blob('coral', 500, { top: '-150px', left: '-110px' }, 15),
    blob('violet', 440, { top: '22%', right: '-150px' }, 13, 1),
    blob('mint', 360, { bottom: '-120px', left: '38%' }, 17, 2.5),
  ],
  // 내 채팅 — 보라가 왼쪽 아래, 코랄이 오른쪽 위
  '/messages': [
    blob('violet', 480, { bottom: '-140px', left: '-120px' }, 16),
    blob('coral', 400, { top: '-120px', right: '-90px' }, 14, 1),
    blob('mint', 340, { top: '48%', right: '-140px' }, 18, 2),
  ],
}
// 그 밖의 서비스 화면 — 은은하게 두 개만
const defaultVariant = [
  blob('violet', 460, { top: '-150px', right: '-130px' }, 14),
  blob('mint', 380, { bottom: '-110px', left: '-100px' }, 16, 2),
]

const route = useRoute()
const blobs = computed(() => {
  const key = Object.keys(variants).find((k) => route.path.startsWith(k))
  return key ? variants[key] : defaultVariant
})
</script>

<template>
  <div class="layout">
    <!-- 물감 블롭 — 랜딩과 같은 auroraShift 로 천천히 흔들린다 -->
    <div class="blobs" aria-hidden="true">
      <div v-for="(style, i) in blobs" :key="route.path + i" class="blob" :style="style" />
    </div>

    <AppHeader />

    <!-- 헤더를 뺀 나머지 높이를 전부 차지한다 (페이지가 세로 중앙 정렬을 할 수 있게) -->
    <main class="content">
      <slot />
    </main>
  </div>
</template>

<style scoped>
/*
  ⚠️ overflow: hidden 을 .layout 에 두면 안쪽의 sticky 헤더가 붙지 않는다.
     (LandingLayout 과 같은 이유 — 블롭 자르기는 .blobs 가 맡는다)
*/
.layout {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  /* 메인(랜딩)과 같은 배경색 */
  background: var(--dm-bg-landing);
}

.blobs {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
}
.blob {
  position: absolute;
  border-radius: 50%;
  animation: auroraShift 14s ease-in-out infinite;
}
@keyframes auroraShift {
  0%,
  100% {
    transform: translate(0, 0) scale(1);
  }
  50% {
    transform: translate(30px, -20px) scale(1.08);
  }
}
@media (prefers-reduced-motion: reduce) {
  .blob {
    animation: none;
  }
}

/* 본문이 블롭 위에 오도록 */
.content {
  position: relative;
  z-index: 1;
  flex: 1;
  display: flex;
  flex-direction: column;
}
</style>
