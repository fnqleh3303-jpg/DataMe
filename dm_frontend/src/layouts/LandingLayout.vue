<!--
  LandingLayout = 랜딩(로그인 전) 화면 뼈대
  Figma 198:1018 — 배경 그라데이션 블롭 3개 + 자체 헤더(198:1033) + 공용 SiteFooter

  앱 화면(DefaultLayout)과 헤더 디자인이 달라서 레이아웃을 따로 뒀다.
-->
<script setup>
import { RouterLink } from 'vue-router'
import SiteFooter from '@/components/common/SiteFooter.vue'
</script>

<template>
  <div class="landing">
    <!-- 배경 블롭 (Figma 198:1021 / 198:1025 / 198:1029) -->
    <div class="blob blob-1" aria-hidden="true" />
    <div class="blob blob-2" aria-hidden="true" />
    <div class="blob blob-3" aria-hidden="true" />

    <!-- Header (Figma 198:1033) -->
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
  min-height: 1200px;
  background: var(--dm-bg-landing);
  font-family: var(--dm-font-en);
  /* 블롭이 좌우로 삐져나가므로 가로만 잘라낸다 */
  overflow-x: clip;
}

/* 헤더/본문/푸터가 블롭 위에 오도록 */
.header,
.content {
  position: relative;
  z-index: 1;
}

.blob {
  position: absolute;
  z-index: 0;
  pointer-events: none;
}
/* 198:1021 — 보라 */
.blob-1 {
  top: -123.77px;
  right: -84.66px;
  width: 563.98px;
  height: 563.98px;
  border-radius: 281.99px;
  background: radial-gradient(
    circle 398.79px at 50% 50%,
    rgba(185, 167, 245, 0.4) 0%,
    rgba(185, 167, 245, 0) 65%
  );
}
/* 198:1025 — 민트 */
.blob-2 {
  top: 147.95px;
  right: 239.24px;
  width: 449.26px;
  height: 449.26px;
  border-radius: 224.63px;
  background: radial-gradient(
    circle 317.67px at 50% 50%,
    rgba(159, 232, 210, 0.45) 0%,
    rgba(159, 232, 210, 0) 65%
  );
}
/* 198:1029 — 살몬 */
.blob-3 {
  bottom: -99.28px;
  left: -50.26px;
  width: 514.63px;
  height: 514.63px;
  border-radius: 257.32px;
  background: radial-gradient(
    circle 363.9px at 50% 50%,
    rgba(255, 180, 163, 0.35) 0%,
    rgba(255, 180, 163, 0) 65%
  );
}

/* Header (Figma 198:1033) */
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 30px 64px;
  white-space: nowrap;
}
.brand {
  font-size: 24px;
  line-height: var(--dm-lh-tight);
  letter-spacing: -0.48px;
  color: var(--dm-violet-18);
}
.header-link {
  font-size: 14.9px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-grey-43);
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
