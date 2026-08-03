<!--
  AppHeader = 로그인 후 서비스 화면이 공유하는 상단 헤더
  Figma: 219:615 (Top Nav) — AppLayout 안에서만 쓰인다.

  메뉴를 추가/수정할 때는 아래 navItems 배열만 고치면 된다.
  아직 만들지 않은 페이지는 to 를 비워두면 링크가 아닌 텍스트로 표시된다.

  돋보기를 누르면 8-8 사용자 검색이 페이지 이동 없이 가운데 상자로 뜬다.

  메인 화면(랜딩)도 이 헤더를 쓴다.
  스크롤을 내려도 메뉴가 사라지지 않도록 헤더는 위에 붙어 있는다(sticky).

  첫 메뉴 "내 프로필 만들기" 는 이름이 어디서든 같고, 언제나 메인 화면의
  대화 분석 구역(#analyze)으로 데려간다. 채팅 업로드는 그 한 곳에서만 한다.
  (예전에는 /upload 라는 업로드 전용 페이지가 따로 있었고 메뉴 이름도
   화면에 따라 "정보 업데이트"로 바뀌었는데, 둘 다 없앴다)
-->
<script setup>
import { ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import NotificationDropdown from '@/components/layout/NotificationDropdown.vue'
import SettingsModal from '@/components/layout/SettingsModal.vue'
import UserSearchModal from '@/components/search/UserSearchModal.vue'
import { useAuthStore } from '@/stores/auth'
import { scrollToId } from '@/utils/scroll'
import iconSearch from '@/assets/icons/search.svg'
import iconBell from '@/assets/icons/bell.svg'
import iconSetting from '@/assets/icons/setting.svg'

// 지금 보고 있는 페이지의 메뉴를 그라데이션으로 강조한다
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 메뉴 목록 (to: 라우터 경로 / 없으면 준비중 메뉴)
const navItems = [
  { label: '내 AI', to: '/chat' },
  { label: '내 프로필', to: '/profile' },
  // 친구 → 팔로우 기능으로 바뀌어 이름만 갈았다 (경로는 그대로 /friends)
  { label: '팔로우', to: '/friends' },
  { label: '내 채팅', to: '/messages' },
]

const isActive = (item) => item.to && route.path.startsWith(item.to)

/*
  "내 프로필 만들기" — 채팅 업로드는 메인 화면의 분석 구역에서만 한다.
  메인에 있으면 그 구역으로 스크롤하고, 다른 화면이면 메인으로 옮긴 뒤
  라우터의 scrollBehavior 가 #analyze 로 내려준다.
*/
function goCreateProfile() {
  if (route.path === '/') {
    scrollToId('analyze')
    return
  }
  router.push({ path: '/', hash: '#analyze' })
}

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

// 로그아웃 (POST /auth/logout) — 끝나면 랜딩으로 보낸다
async function onLogout() {
  await auth.logout()
  router.push('/')
}
</script>

<template>
  <header class="header">
    <RouterLink to="/" class="logo">DataMe</RouterLink>

    <div class="menu">
      <!--
        로그인 전에는 검색과 로그인만 남긴다.
        (v-if 라 DOM 에서 아예 빠진다 — 숨기기만 하면 키보드로 눌러버릴 수 있다)
      -->
      <template v-if="auth.isLoggedIn">
        <!-- 채팅 업로드로 가는 유일한 입구 (메인 화면의 분석 구역) -->
        <button type="button" class="nav-item nav-btn" @click="goCreateProfile">
          내 프로필 만들기
        </button>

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

      <!-- 알림·설정은 내 계정에 딸린 기능이라 로그인 후에만 둔다 -->
      <template v-if="auth.isLoggedIn">
        <button type="button" class="icon-btn" aria-label="알림" @click.stop="toggleNotifications">
          <img :src="iconBell" alt="" width="24" height="24" />
        </button>

        <NotificationDropdown
          v-if="notifOpen"
          :style="{ top: notifPos.top + 'px', left: notifPos.left + 'px' }"
          @close="notifOpen = false"
        />

        <button type="button" class="icon-btn" aria-label="설정" @click="settingsOpen = true">
          <img :src="iconSetting" alt="" width="24" height="24" />
        </button>

        <SettingsModal :open="settingsOpen" @close="settingsOpen = false" />
      </template>

      <!-- 로그인 전에는 로그인, 로그인 후에는 로그아웃 -->
      <RouterLink v-if="!auth.isLoggedIn" to="/login" class="login-link">로그인</RouterLink>
      <button v-else type="button" class="login-link" @click="onLogout">로그아웃</button>
    </div>

    <!-- 8-8 · 8-8-a. 사용자 검색 — 뒤 배경을 흐린 채 가운데 뜬다 -->
    <UserSearchModal :open="searchOpen" @close="searchOpen = false" />
  </header>
</template>

<style scoped>
/*
  스크롤을 내려도 메뉴가 사라지지 않게 위에 붙어 있는다.
  랜딩의 배경(물감 블롭)이 헤더 뒤로 비쳐 보이도록 반투명 + blur 로 뒀다.
  z-index 는 모달 막(100)보다 낮게 둬서 모달이 헤더를 덮는다.
*/
.header {
  position: sticky;
  top: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 32px;
  height: 100px;
  padding: 14px 40px;
  background: color-mix(in srgb, var(--dm-bg) 80%, transparent);
  backdrop-filter: blur(12px);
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
/* 구역으로 내려가는 메뉴는 button 이라 기본 모양을 지워 링크와 같게 맞춘다 */
.nav-btn {
  border: none;
  background: transparent;
  font-family: inherit;
  cursor: pointer;
}

/* 로그아웃은 button 이라 기본 모양을 지워 링크와 같게 맞춘다 */
.login-link {
  margin-left: 4px;
  padding: 8px 14px;
  border: none;
  background: transparent;
  font-family: inherit;
  cursor: pointer;
  border-radius: 8px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
  transition:
    background 0.2s,
    color 0.2s;
}
.login-link:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}

/* 현재 위치를 나타내는 강조 메뉴 */
.nav-item.primary {
  background: var(--dm-gradient-brand);
  color: #fff;
}

/* 돋보기·알림·설정 — 세 아이콘 모두 같은 패딩으로 간격을 맞춘다
   (예전에는 설정만 padding 8/14 라 벨↔설정 사이만 벌어져 보였다) */
.icon-btn {
  display: grid;
  place-items: center;
  padding: 8px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  transition: opacity 0.2s;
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
