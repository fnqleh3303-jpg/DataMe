<!--
  LandingLayout = 랜딩(로그인 전) 화면 뼈대
  기준: prism_design 수정본.html — 배경 블롭 3개(auroraShift) + 자체 헤더 + 공용 SiteFooter

  앱 화면(DefaultLayout)과 헤더 디자인이 달라서 레이아웃을 따로 뒀다.
-->
<script setup>
import { RouterLink } from 'vue-router'
import SiteFooter from '@/components/common/SiteFooter.vue'
</script>

<template>
  <div class="landing">
    <!-- 배경 블롭 (auroraShift 로 천천히 떠다님) -->
    <div class="blobs" aria-hidden="true">
      <div class="blob blob-1" />
      <div class="blob blob-2" />
      <div class="blob blob-3" />
    </div>

    <!-- Header -->
    <header class="header">
      <RouterLink to="/" class="brand">DataMe</RouterLink>
      <RouterLink to="/login" class="header-link">로그인</RouterLink>
    </header>

    <main class="content">
      <slot />
    </main>

    <SiteFooter />
  </div>
</template>

<style scoped>
.landing {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: var(--dm-bg-landing);
  color: var(--dm-violet-18);
  font-family: var(--dm-font-landing);
  word-break: keep-all;
  overflow: hidden;
}

/* 헤더/본문이 블롭 위에 오도록 */
.header,
.content {
  position: relative;
  z-index: 1;
}

.blobs {
  position: absolute;
  inset: 0;
  pointer-events: none;
}
.blob {
  position: absolute;
  border-radius: 50%;
}
/* 보라 */
.blob-1 {
  top: -120px;
  right: -80px;
  width: 560px;
  height: 560px;
  background: radial-gradient(circle, rgba(185, 167, 245, 0.4), rgba(185, 167, 245, 0) 65%);
  animation: auroraShift 12s ease-in-out infinite;
}
/* 민트 */
.blob-2 {
  top: 180px;
  right: 280px;
  width: 420px;
  height: 420px;
  background: radial-gradient(circle, rgba(159, 232, 210, 0.45), rgba(159, 232, 210, 0) 65%);
  animation: auroraShift 14s ease-in-out 2s infinite;
}
/* 살몬 */
.blob-3 {
  bottom: -100px;
  left: -60px;
  width: 480px;
  height: 480px;
  background: radial-gradient(circle, rgba(255, 180, 163, 0.35), rgba(255, 180, 163, 0) 65%);
  animation: auroraShift 16s ease-in-out 1s infinite;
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

/* Header — 테두리 없음 */
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 30px 64px;
  white-space: nowrap;
}
.brand {
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-18);
}
.header-link {
  font-size: 15px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-grey-43);
}
.header-link:hover {
  color: #5d48b8;
}

.content {
  flex: 1;
  display: flex;
  flex-direction: column;
}

@media (max-width: 1200px) {
  .header {
    padding: 30px 32px;
  }
}
</style>
