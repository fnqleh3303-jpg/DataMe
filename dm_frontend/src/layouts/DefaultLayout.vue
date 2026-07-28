<!--
  DefaultLayout = 앱 화면(회원가입 등)이 공유하는 뼈대
  Figma: 206:744 (Header) + 공용 SiteFooter
-->
<script setup>
import { RouterLink } from 'vue-router'
import SiteFooter from '@/components/common/SiteFooter.vue'
</script>

<template>
  <div class="layout">
    <!-- Header (Figma 206:744) -->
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
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--dm-bg);
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 100px;
  padding: 20px 88px;
  background: var(--dm-bg);
  border: 1px solid var(--dm-border-violet-40);
  white-space: nowrap;
}
.brand {
  font-size: 18px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.header-link {
  font-size: 14px;
  font-weight: 400;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.content {
  flex: 1;
  display: flex;
  flex-direction: column;
}

@media (max-width: 1200px) {
  .header {
    padding: 20px 32px;
  }
}
</style>
