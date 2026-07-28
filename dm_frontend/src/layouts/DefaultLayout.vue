<!--
  DefaultLayout = "공통 인테리어"
  어느 페이지를 가도 똑같이 보이는 부분(상단 헤더 / 하단 푸터)을 담는다.
  가운데 <slot /> 자리에 각 페이지(views)의 내용이 끼워진다.
-->
<script setup>
import { RouterLink } from 'vue-router'
</script>

<template>
  <div class="layout">
    <header class="header">
      <RouterLink to="/" class="logo">DM</RouterLink>
      <nav class="nav">
        <RouterLink to="/">Home</RouterLink>
        <RouterLink to="/about">About</RouterLink>
      </nav>
    </header>

    <!-- 페이지 내용이 여기 들어온다 -->
    <main class="content">
      <slot />
    </main>

    <footer class="footer">© 2026 DM</footer>
  </div>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}
.header {
  display: flex;
  align-items: center;
  gap: 1.5rem;
  padding: 1rem 2rem;
  border-bottom: 1px solid var(--color-border);
}
.logo {
  font-weight: bold;
}
.nav {
  display: flex;
  gap: 1rem;
}
.content {
  flex: 1;
  padding: 2rem;
  max-width: 1024px;
  margin: 0 auto;
  width: 100%;
}
.footer {
  padding: 1rem 2rem;
  border-top: 1px solid var(--color-border);
  font-size: 0.85rem;
  text-align: center;
}
</style>
