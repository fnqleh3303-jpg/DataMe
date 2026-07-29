<!--
  InboxSidebar = 메시지함 화면의 왼쪽 사이드바
  Figma: 240:869 (Sidebar)

  구조: "메시지함" 타이틀 + 공개 요청 버튼 → 받은/보낸 대화 토글 → 대화 행 목록(스크롤)
  대화 데이터는 부모(ChatInboxView)가 들고 있고, 여기는 이벤트만 올린다.
-->
<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'
import iconMessage from '@/assets/icons/message.svg'
import iconMeatball from '@/assets/icons/meatball.svg'

defineProps({
  // 'received' | 'sent'
  activeTab: { type: String, required: true },
  // [{ id, name, unread, lastAt }]
  chats: { type: Array, default: () => [] },
  selectedId: { type: Number, default: null },
})

const emit = defineEmits(['change-tab', 'select', 'share', 'block', 'report', 'leave'])

// ⋯ 메뉴: 어느 대화의 메뉴가 열려 있는지 (바깥 클릭/스크롤 시 닫힘)
const openMenuId = ref(null)
// ⋯ 버튼 위치 기준으로 오른쪽 방향으로 펼친다.
// 사이드바(360px) 밖으로 넘어가야 해서 fixed 로 띄운다 (스크롤 영역에 잘리지 않게)
const menuPos = ref({ top: 0, left: 0 })

function toggleMenu(event, id) {
  if (openMenuId.value === id) {
    openMenuId.value = null
    return
  }
  const rect = event.currentTarget.getBoundingClientRect()
  // 화면 오른쪽 끝에서는 메뉴가 뷰포트 밖으로 나가지 않게 안쪽으로 붙인다
  const MENU_WIDTH = 132
  menuPos.value = {
    top: rect.bottom + 6,
    left: Math.min(rect.left, window.innerWidth - MENU_WIDTH - 8),
  }
  openMenuId.value = id
}
function closeMenu() {
  openMenuId.value = null
}
function onMenuAction(event, action, chat) {
  event.stopPropagation()
  emit(action, chat)
  closeMenu()
}
onMounted(() => {
  document.addEventListener('click', closeMenu)
  // fixed 메뉴가 스크롤을 따라가지 못하므로 스크롤하면 닫는다
  document.addEventListener('scroll', closeMenu, true)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', closeMenu)
  document.removeEventListener('scroll', closeMenu, true)
})
</script>

<template>
  <aside class="sidebar">
    <!-- SBHead (240:870) -->
    <div class="head">
      <div class="title-row">
        <p class="title">메시지함</p>
        <!-- 공개 요청 (240:877) -->
        <button type="button" class="share-btn" @click="emit('share')">
          <img :src="iconMessage" alt="" width="24" height="24" />
          공개 요청
        </button>
      </div>

      <!-- 받은/보낸 토글 (240:872) -->
      <div class="toggle">
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'received' }"
          @click="emit('change-tab', 'received')"
        >
          받은 대화
        </button>
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'sent' }"
          @click="emit('change-tab', 'sent')"
        >
          보낸 대화
        </button>
      </div>
    </div>

    <!-- 대화 행 목록 (240:881) -->
    <div class="list">
      <div
        v-for="c in chats"
        :key="c.id"
        class="row"
        :class="{ selected: c.id === selectedId }"
        role="button"
        tabindex="0"
        @click="emit('select', c)"
        @keydown.enter="emit('select', c)"
      >
        <ProfileAvatar :size="44" :initial="c.name[0]" />
        <div class="info">
          <span class="name" :class="{ unread: c.unread > 0 }">{{ c.name }}</span>
          <span class="desc">
            <template v-if="c.unread > 0">
              <b>새 메시지 {{ c.unread }}개</b>
              <span class="dot">·</span>
              {{ c.lastAt }}
            </template>
            <template v-else>마지막 대화 {{ c.lastAt }}</template>
          </span>
        </div>
        <button
          type="button"
          class="more"
          aria-label="더보기"
          @click.stop="toggleMenu($event, c.id)"
        >
          <img :src="iconMeatball" alt="" width="24" height="24" />
        </button>

        <!-- ⋯ 메뉴 (인스타그램식, 버튼에서 오른쪽으로 펼쳐짐) -->
        <div
          v-if="openMenuId === c.id"
          class="row-menu"
          :style="{ top: menuPos.top + 'px', left: menuPos.left + 'px' }"
          @click.stop
        >
          <button type="button" class="menu-item" @click="onMenuAction($event, 'block', c)">
            차단하기
          </button>
          <button type="button" class="menu-item" @click="onMenuAction($event, 'report', c)">
            신고하기
          </button>
          <button type="button" class="menu-item danger" @click="onMenuAction($event, 'leave', c)">
            나가기
          </button>
        </div>
      </div>

      <p v-if="chats.length === 0" class="empty">아직 대화가 없어요</p>
    </div>
  </aside>
</template>

<style scoped>
/* Figma 240:869 — 폭 360 */
.sidebar {
  display: flex;
  flex-direction: column;
  width: 360px;
  flex-shrink: 0;
  background: var(--dm-bg);
  border-right: 1px solid var(--dm-border-violet-30);
}

.head {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 18px 20px 14px;
}
.title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.title {
  font-size: 25px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
/* 공개 요청 (h30, radius 8) */
.share-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 30px;
  padding: 8px 16px;
  border: 1px solid var(--dm-border-violet-35);
  border-radius: 8px;
  background: var(--dm-surface-violet-14);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  color: var(--dm-brand-purple);
  white-space: nowrap;
  cursor: pointer;
  transition: filter 0.2s;
}
.share-btn:hover {
  filter: brightness(0.97);
}
.share-btn img {
  display: block;
}

/* 토글 — 나 자신과 대화 화면과 동일 스타일 (h45, p3, radius 10) */
.toggle {
  display: flex;
  gap: 4px;
  height: 45px;
  padding: 3px;
  border-radius: 10px;
  background: var(--dm-surface-violet-12);
  border: 1px solid var(--dm-border-violet-30);
}
.tab {
  flex: 1 0 0;
  min-width: 0;
  height: 39px;
  border: none;
  border-radius: 7px;
  background: transparent;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  cursor: pointer;
  white-space: nowrap;
}
.tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}

/* 목록 — 여기만 스크롤 */
.list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
}

/* 대화 행 (240:896 — h80, px20) */
.row {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  height: 80px;
  flex-shrink: 0;
  padding: 13px 20px;
  border: none;
  background: transparent;
  text-align: left;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s;
}
.row:hover {
  background: var(--dm-surface-white-50);
}
.row.selected {
  background: var(--dm-surface-violet-12);
}

.info {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.name {
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.name.unread {
  font-weight: 700;
}
.desc {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}
.desc b {
  font-weight: 700;
}

.more {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  flex-shrink: 0;
  padding: 0;
  border: none;
  background: transparent;
  border-radius: 6px;
  cursor: pointer;
  transition: opacity 0.2s;
}
.more:hover {
  opacity: 0.6;
}
.more img {
  display: block;
}

/* ⋯ 메뉴 드롭다운 — 버튼 왼쪽 끝에서 오른쪽으로 펼쳐진다 (좌표는 인라인 style) */
.row-menu {
  position: fixed;
  z-index: 50;
  display: flex;
  flex-direction: column;
  min-width: 132px;
  padding: 6px;
  background: #fff;
  border: 1px solid var(--dm-border-violet-30);
  border-radius: 12px;
  box-shadow: var(--dm-shadow-lift);
}
.menu-item {
  padding: 10px 14px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-family: inherit;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: left;
  cursor: pointer;
  transition: background 0.15s;
}
.menu-item:hover {
  background: var(--dm-surface-violet-12);
}
/* 나가기: 위험 동작 */
.menu-item.danger {
  color: var(--dm-red-62);
}

.empty {
  padding: 24px;
  font-size: 13px;
  color: var(--dm-text-muted);
  text-align: center;
}

/* 좁은 화면: 사이드바가 위로 접힌다 */
@media (max-width: 1000px) {
  .sidebar {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid var(--dm-border-violet-30);
  }
  .list {
    max-height: 280px;
  }
}
</style>
