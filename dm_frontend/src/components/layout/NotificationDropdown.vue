<!--
  NotificationDropdown = 헤더 벨 아이콘을 누르면 뜨는 알림 패널
  Figma: 289:1274 (11-1a. 알림 드롭다운)

  "읽지 않은 것만" 스위치를 켜면 안 읽은 알림만 남는다.
  알림을 누르면 읽음 처리, "모든 알림 보기"를 누르면 알림 페이지로 간다.
  위치(top/left)는 AppHeader 가 벨 버튼 기준으로 계산해서 내려준다.
-->
<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { useNotificationStore } from '@/stores/notifications'
import BaseToggle from '@/components/common/BaseToggle.vue'

const emit = defineEmits(['close'])
const router = useRouter()
const store = useNotificationStore()

// 읽지 않은 것만 보기 스위치 (Figma 289:1279)
const unreadOnly = ref(false)

// 드롭다운은 최근 4개까지만 보여준다 (전체는 알림 페이지에서)
const visible = computed(() => {
  const list = unreadOnly.value ? store.items.filter((n) => n.unread) : store.items
  return list.slice(0, 4)
})

function onRowClick(item) {
  store.markRead(item.id)
}

function goAll() {
  emit('close')
  router.push('/notifications')
}

// 바깥 클릭/스크롤 시 닫기 (패널 안 클릭은 @click.stop 으로 막는다)
function close() {
  emit('close')
}
onMounted(() => {
  document.addEventListener('click', close)
  document.addEventListener('scroll', close, true)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', close)
  document.removeEventListener('scroll', close, true)
})
</script>

<template>
  <div class="panel" @click.stop>
    <!-- PanelHeader (289:1275) -->
    <div class="head">
      <p class="head-title">알림</p>
      <label class="unread-toggle">
        <span class="toggle-label">읽지 않은 것만</span>
        <BaseToggle v-model="unreadOnly" />
      </label>
    </div>

    <div class="divider" />

    <!-- NotificationRow (289:1283) -->
    <button
      v-for="n in visible"
      :key="n.id"
      type="button"
      class="row"
      :class="{ unread: n.unread }"
      @click="onRowClick(n)"
    >
      <span class="icon-circle" :class="n.tone">{{ n.icon }}</span>
      <span class="text-col">
        <span class="row-title">{{ n.title }}</span>
        <span class="row-time">{{ n.time }}</span>
      </span>
      <span v-if="n.unread" class="unread-dot" aria-label="읽지 않음" />
    </button>

    <p v-if="visible.length === 0" class="empty">새 알림이 없어요</p>

    <div class="divider" />

    <!-- Footer (289:1310) -->
    <button type="button" class="footer" @click="goAll">모든 알림 보기</button>
  </div>
</template>

<style scoped>
/* 패널 (289:1274 — radius 16, 흰 배경 92%, 그림자) */
.panel {
  position: fixed;
  z-index: 60;
  display: flex;
  flex-direction: column;
  width: 380px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 16px;
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.14);
  backdrop-filter: blur(6px);
  overflow: hidden;
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 18px 20px 14px;
}
.head-title {
  font-size: 17px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

/* 읽지 않은 것만 스위치 (289:1277 — 토글은 BaseToggle 공용 부품) */
.unread-toggle {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}
.toggle-label {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}

.divider {
  height: 1px;
  width: 100%;
  background: var(--dm-surface-violet-12);
}

/* 알림 행 (289:1283) */
.row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 12px 20px;
  border: none;
  background: transparent;
  text-align: left;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.15s;
}
.row:hover {
  background: var(--dm-surface-violet-12);
}
/* 읽지 않은 알림은 배경도 살짝 어둡게 (읽으면 원래대로) */
.row.unread {
  background: var(--dm-surface-violet-14);
}
.row.unread:hover {
  background: var(--dm-surface-violet-18);
}

.icon-circle {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 50%;
  font-size: 16px;
  line-height: 1;
}
.icon-circle.violet {
  background: rgba(184, 166, 232, 0.2);
}
.icon-circle.mint {
  background: rgba(153, 229, 199, 0.2);
}
.icon-circle.coral {
  background: rgba(250, 148, 140, 0.2);
}

.text-col {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.row-title {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.row-time {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: rgba(111, 101, 139, 0.8);
}

.unread-dot {
  width: 8px;
  height: 8px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--dm-brand-coral);
}

.empty {
  padding: 24px;
  font-size: 13px;
  color: var(--dm-text-muted);
  text-align: center;
}

.footer {
  width: 100%;
  padding: 12px 0 14px;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  color: var(--dm-text-heading);
  cursor: pointer;
  transition: background 0.15s;
}
.footer:hover {
  background: var(--dm-surface-violet-12);
}
</style>
