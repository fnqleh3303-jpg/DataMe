<!--
  AppHeader = 로그인 후 서비스 화면이 공유하는 상단 헤더
  Figma: 219:615 (Top Nav) — AppLayout 안에서만 쓰인다.

  메뉴를 추가/수정할 때는 아래 navItems 배열만 고치면 된다.
  아직 만들지 않은 페이지는 to 를 비워두면 링크가 아닌 텍스트로 표시된다.

  돋보기를 누르면 8-8 사용자 검색이 페이지 이동 없이 가운데 상자로 뜬다.
-->
<script setup>
import { ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import NotificationDropdown from '@/components/layout/NotificationDropdown.vue'
import SettingsModal from '@/components/layout/SettingsModal.vue'
import UserSearchModal from '@/components/search/UserSearchModal.vue'
import iconSearch from '@/assets/icons/search.svg'
import iconBell from '@/assets/icons/bell.svg'
import iconSetting from '@/assets/icons/setting.svg'

// 메뉴 목록 (to: 라우터 경로 / 없으면 준비중 메뉴)
const navItems = [
  { label: '정보 업데이트', to: '/upload' },
  { label: '내 AI', to: '/chat' },
  { label: '내 프로필', to: '/profile' },
  // 친구 → 팔로우 기능으로 바뀌어 이름만 갈았다 (경로는 그대로 /friends)
  { label: '팔로우', to: '/friends' },
  { label: '내 채팅', to: '/messages' },
]

// 지금 보고 있는 페이지의 메뉴를 그라데이션으로 강조한다
const route = useRoute()
const isActive = (item) => item.to && route.path.startsWith(item.to)

// 8-8 사용자 검색 상자
const searchOpen = ref(false)
// 검색 결과를 눌러 페이지가 바뀌면 상자를 닫는다
watch(
  () => route.fullPath,
  () => {
    searchOpen.value = false
  },
)
// 알림 드롭다운 — 벨 버튼 아래에 오른쪽 끝을 맞춰 띄운다
const notifOpen = ref(false)
const notifPos = ref({ top: 0, left: 0 })

function toggleNotifications(event) {
  if (notifOpen.value) {
    notifOpen.value = false
    return
  }
  const rect = event.currentTarget.getBoundingClientRect()
  const PANEL_WIDTH = 380
  notifPos.value = {
    top: rect.bottom + 10,
    left: Math.max(8, rect.right - PANEL_WIDTH),
  }
  notifOpen.value = true
}

// 설정 — 페이지가 아니라 가운데 뜨는 모달로 연다
const settingsOpen = ref(false)
</script>

<template>
  <header class="header">
    <RouterLink to="/" class="logo">DataMe</RouterLink>

    <div class="menu">
      <template v-for="item in navItems" :key="item.label">
        <RouterLink
          v-if="item.to"
          :to="item.to"
          class="nav-item"
          :class="{ primary: isActive(item) }"
        >
          {{ item.label }}
        </RouterLink>
        <span v-else class="nav-item">{{ item.label }}</span>
      </template>

      <button
        type="button"
        class="icon-btn"
        aria-label="사용자 검색"
        :aria-expanded="searchOpen"
        @click="searchOpen = true"
      >
        <img :src="iconSearch" alt="" width="24" height="24" />
      </button>

      <button type="button" class="icon-btn" aria-label="알림" @click.stop="toggleNotifications">
        <img :src="iconBell" alt="" width="24" height="24" />
      </button>

      <NotificationDropdown
        v-if="notifOpen"
        :style="{ top: notifPos.top + 'px', left: notifPos.left + 'px' }"
        @close="notifOpen = false"
      />

      <!-- 설정만 다른 메뉴처럼 좌우 여백을 갖는다 (디자인 그대로) -->
      <button type="button" class="icon-btn boxed" aria-label="설정" @click="settingsOpen = true">
        <img :src="iconSetting" alt="" width="24" height="24" />
      </button>

      <SettingsModal :open="settingsOpen" @close="settingsOpen = false" />
    </div>

    <!-- 8-8 · 8-8-a. 사용자 검색 — 뒤 배경을 흐린 채 가운데 뜬다 -->
    <UserSearchModal :open="searchOpen" @close="searchOpen = false" />
  </header>
</template>

<style scoped>
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 32px;
  height: 100px;
  padding: 14px 40px;
  background: var(--dm-bg);
  border-bottom: 1px solid var(--dm-border-violet-40);
}

.logo {
  font-size: 17px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.menu {
  display: flex;
  align-items: center;
  gap: 8px;
}

.nav-item {
  padding: 8px 14px;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  transition: color 0.2s;
}
.nav-item:not(.primary):hover {
  color: var(--dm-brand-purple);
}

/* 현재 위치를 나타내는 강조 메뉴 */
.nav-item.primary {
  background: var(--dm-gradient-brand);
  color: #fff;
}

.icon-btn {
  display: grid;
  place-items: center;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  transition: opacity 0.2s;
}
.icon-btn.boxed {
  padding: 8px 14px;
}
.icon-btn:hover {
  opacity: 0.65;
}
.icon-btn img {
  display: block;
}

@media (max-width: 1100px) {
  .header {
    padding: 14px 20px;
  }
  /* 좁은 화면에서는 메뉴 글자를 접고 아이콘만 남긴다 */
  .nav-item:not(.primary) {
    display: none;
  }
}
</style>
