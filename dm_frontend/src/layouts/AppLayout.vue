<!--
  AppLayout = 로그인 후 서비스 화면이 공유하는 뼈대
  Figma: 219:615 (Top Nav) — 채팅 업로드 / 분석 진행 중 화면이 쓴다.

  DefaultLayout(로그인·회원가입: 간단한 헤더 + 푸터)과 달리
  전체 메뉴가 있는 AppHeader 를 쓰고 푸터는 없다. (디자인에 푸터가 없음)

  라우트에 meta: { layout: 'app' } 를 주면 App.vue 가 이 레이아웃을 씌운다.
-->
<script setup>
import AppHeader from '@/components/layout/AppHeader.vue'
</script>

<template>
  <div class="layout">
    <AppHeader />

    <!-- 헤더를 뺀 나머지 높이를 전부 차지한다 (페이지가 세로 중앙 정렬을 할 수 있게) -->
    <main class="content">
      <slot />
    </main>
  </div>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--dm-bg);
}

.content {
  flex: 1;
  display: flex;
  flex-direction: column;
}
</style>
