<!--
  LandingLayout = 랜딩 화면 뼈대
  기준: prism_design 수정본.html — 배경 블롭 3개(auroraShift) + 공용 SiteFooter

  헤더는 서비스 화면과 같은 AppHeader 를 쓴다.
  (예전에는 브랜드 + 로그인만 있는 자체 헤더였는데, 메뉴가 부족하고
   스크롤을 내리면 사라져서 같은 헤더로 통일했다)

  이 레이아웃이 남아 있는 이유는 배경 블롭 · 랜딩 글꼴 · 푸터 때문이다.
-->
<script setup>
import SiteFooter from '@/components/common/SiteFooter.vue'
import AppHeader from '@/components/layout/AppHeader.vue'
</script>

<template>
  <div class="landing">
    <!-- 배경 블롭 (auroraShift 로 천천히 떠다님) -->
    <div class="blobs" aria-hidden="true">
      <div class="blob blob-1" />
      <div class="blob blob-2" />
      <div class="blob blob-3" />
    </div>

    <!--
      서비스 화면과 같은 헤더를 쓴다 (내 AI · 내 프로필 · 팔로우 · 내 채팅 · 검색 · 알림 · 설정).
      메인에서는 첫 메뉴가 "내 프로필 만들기"로 바뀌어 아래 분석 구역으로 내려간다.
      헤더가 sticky 라 스크롤을 내려도 사라지지 않는다.
    -->
    <AppHeader />

    <main class="content">
      <slot />
    </main>

    <SiteFooter />
  </div>
</template>

<style scoped>
/*
  ⚠️ overflow: hidden 을 여기 두면 안쪽의 sticky 헤더가 붙지 않는다.
     (overflow 가 있는 조상은 스크롤 컨테이너가 되고, 그 컨테이너는
      스크롤되지 않으므로 sticky 가 동작하지 않는다)
     그래서 블롭을 자르는 일은 .blobs 가 맡는다 — 두 상자의 크기가 같아
     잘리는 모습은 예전과 똑같다.
*/
.landing {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: var(--dm-bg-landing);
  color: var(--dm-violet-18);
  font-family: var(--dm-font-landing);
  word-break: keep-all;
}

/* 본문이 블롭 위에 오도록 */
.content {
  position: relative;
  z-index: 1;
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

.content {
  flex: 1;
  display: flex;
  flex-direction: column;
}
</style>
