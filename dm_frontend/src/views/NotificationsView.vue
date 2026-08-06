<!--
  NotificationsView = 알림 전체보기 페이지 ('/notifications')
  Figma: 284:1260 (11-1b. 알림 전체보기)

  헤더 드롭다운의 "모든 알림 보기"로 들어온다.
  드롭다운과 같은 스토어를 써서 읽음 상태가 서로 반영된다.

  ⚠️ 시안(1.4배 스케일)을 다른 화면과 같은 기준으로 축소해서 구현했다.
-->
<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useNotificationStore } from '@/stores/notifications'

const router = useRouter()
const store = useNotificationStore()

// 들어올 때 서버에서 최신 목록을 가져온다
store.fetch()

// 전체 / 읽지 않음 탭 (284:1292)
const activeTab = ref('all') // 'all' | 'unread'

const filtered = computed(() =>
  activeTab.value === 'unread' ? store.items.filter((n) => n.unread) : store.items,
)
const todayItems = computed(() => filtered.value.filter((n) => n.group === 'today'))
const earlierItems = computed(() => filtered.value.filter((n) => n.group === 'earlier'))

function onCardClick(item) {
  // 안 읽은 알림일 때만 읽음 API 가 나간다 (스토어에서 걸러줌)
  store.markRead(item.id)
  if (item.to) router.push(item.to)
}
</script>

<template>
  <div class="page">
    <div class="column">
      <!-- TitleBlock (284:1348) -->
      <p class="eyebrow">알림 센터</p>
      <h1 class="title">모든 알림</h1>
      <p class="subtitle">받은 알림을 한눈에 확인하고 관리하세요.</p>

      <!-- Tabs (284:1292) + 전체 읽기 -->
      <div class="tabs">
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'all' }"
          @click="activeTab = 'all'"
        >
          전체
        </button>
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'unread' }"
          @click="activeTab = 'unread'"
        >
          읽지 않음
        </button>

        <button
          type="button"
          class="read-all"
          :disabled="store.unreadCount === 0"
          @click="store.markAllRead()"
        >
          전체 읽기
        </button>
      </div>

      <!-- 오늘 (284:1298) -->
      <template v-if="todayItems.length">
        <p class="group-label">오늘</p>
        <div v-for="n in todayItems" :key="n.id" class="card" :class="{ unread: n.unread }">
          <button type="button" class="card-main" @click="onCardClick(n)">
            <span class="icon-circle" :class="n.tone">{{ n.icon }}</span>
            <span class="text-col">
              <span class="card-title">{{ n.title }}</span>
              <!-- 제목이 "무슨 일", content 가 "누가·무엇을" 이다. 여기서는 다 보여준다 -->
              <span v-if="n.content" class="card-content">{{ n.content }}</span>
              <span class="card-time">{{ n.time }}</span>
            </span>
            <span v-if="n.unread" class="unread-dot" aria-label="읽지 않음" />
          </button>
          <button type="button" class="card-x" aria-label="알림 삭제" @click="store.remove(n.id)">
            ×
          </button>
        </div>
      </template>

      <!-- 이전 (284:1324) -->
      <template v-if="earlierItems.length">
        <p class="group-label earlier">이전</p>
        <div v-for="n in earlierItems" :key="n.id" class="card" :class="{ unread: n.unread }">
          <button type="button" class="card-main" @click="onCardClick(n)">
            <span class="icon-circle" :class="n.tone">{{ n.icon }}</span>
            <span class="text-col">
              <span class="card-title">{{ n.title }}</span>
              <!-- 제목이 "무슨 일", content 가 "누가·무엇을" 이다. 여기서는 다 보여준다 -->
              <span v-if="n.content" class="card-content">{{ n.content }}</span>
              <span class="card-time">{{ n.time }}</span>
            </span>
            <span v-if="n.unread" class="unread-dot" aria-label="읽지 않음" />
          </button>
          <button type="button" class="card-x" aria-label="알림 삭제" @click="store.remove(n.id)">
            ×
          </button>
        </div>
      </template>

      <p v-if="filtered.length === 0" class="empty">
        {{ store.error ?? (activeTab === 'unread' ? '읽지 않은 알림이 없어요' : '알림이 없어요') }}
      </p>
    </div>
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

/* Figma 284:1290 Column (1064px, 1.4배) → 760px 로 축소 */
.column {
  display: flex;
  flex-direction: column;
  width: 760px;
  max-width: 100%;
  padding: 28px 24px 40px;
}

/* TitleBlock (284:1348) */
.eyebrow {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.title {
  margin-top: 8px;
  font-size: 26px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.subtitle {
  margin-top: 8px;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 알약 탭 (284:1293) */
.tabs {
  display: flex;
  gap: 8px;
  margin-top: 24px;
}
.tab {
  padding: 10px 18px;
  border: none;
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-violet-12);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition: background 0.2s;
}
.tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
}

/* 전체 읽기 — 탭 줄 오른쪽 끝 (안 읽은 게 없으면 흐려진다) */
.read-all {
  margin-left: auto;
  padding: 0;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
  cursor: pointer;
}
.read-all:hover:not(:disabled) {
  text-decoration: underline;
}
.read-all:disabled {
  color: var(--dm-text-muted);
  opacity: 0.5;
  cursor: default;
}

/* 시간 그룹 라벨 (284:1298) */
.group-label {
  margin: 24px 0 12px;
  font-size: 13px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.group-label.earlier {
  margin-top: 32px;
}

/* 알림 카드 (284:1300 — radius 22.4→16, px 28→20, py 25.2→18)
   본문 버튼과 삭제 버튼이 나란히 놓인다 */
.card {
  display: flex;
  align-items: center;
  width: 100%;
  padding-right: 14px;
  border: 1px solid var(--dm-border-violet-45);
  border-radius: 16px;
  background: var(--dm-surface-white-65);
  transition: background 0.2s;
}
.card + .card {
  margin-top: 12px;
}
/* 읽지 않은 알림은 연보라 배경 (284:1300) */
.card.unread {
  background: rgba(184, 166, 232, 0.2);
}
.card:hover {
  background: var(--dm-white-75);
}
.card-main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 8px 18px 20px;
  border: none;
  background: transparent;
  text-align: left;
  font-family: inherit;
  cursor: pointer;
}
/* 알림 삭제 x */
.card-x {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border: none;
  border-radius: 50%;
  background: transparent;
  font-size: 18px;
  line-height: 1;
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    background 0.15s,
    color 0.15s;
}
.card-x:hover {
  background: var(--dm-surface-violet-18);
  color: var(--dm-text-heading);
}

/* 아이콘 원 (61.6 → 44) */
.icon-circle {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 50%;
  font-size: 18px;
  line-height: 1;
}
.icon-circle.violet {
  background: rgba(184, 166, 232, 0.2);
}
.icon-circle.mint {
  background: rgba(153, 229, 199, 0.2);
}
.icon-circle.blue {
  background: var(--dm-blue-81-22);
}
.icon-circle.coral {
  background: rgba(250, 148, 140, 0.2);
}

.text-col {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.card-title {
  font-size: 15px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
/* 여기는 읽는 화면이라 자르지 않고 줄바꿈으로 다 보여준다 */
.card-content {
  font-size: 13.5px;
  line-height: 20px;
  color: var(--dm-text-muted);
  overflow-wrap: anywhere;
}
.card-time {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: rgba(111, 101, 139, 0.8);
}

/* 읽지 않음 점 (12.6 → 9) */
.unread-dot {
  width: 9px;
  height: 9px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--dm-brand-coral);
}

.empty {
  padding: 40px;
  font-size: 13px;
  color: var(--dm-text-muted);
  text-align: center;
}

@media (max-width: 800px) {
  .column {
    padding: 24px 16px 32px;
  }
}
</style>
