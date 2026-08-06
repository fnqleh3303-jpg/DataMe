<!--
  NotificationDropdown = 헤더 벨 아이콘을 누르면 뜨는 알림 패널
  Figma: 289:1274 (11-1a. 알림 드롭다운)

  알림을 누르면 읽음 처리, "모든 알림 보기"를 누르면 알림 페이지로 간다.
  (읽지 않은 것만 필터는 여기 두면 답답해 보여서 뺐다 — 알림 페이지의 탭에 있다)
  위치(top/left)는 AppHeader 가 벨 버튼 기준으로 계산해서 내려준다.

  대화 분석이 돌고 있으면 맨 위에 고정 줄이 하나 붙는다.
  (진행률 게이지바 + 오른쪽에 도는 아이콘 — 읽음 처리 대상이 아니고 스위치와 무관하게 항상 보인다)
-->
<script setup>
import { computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { useNotificationStore } from '@/stores/notifications'

const emit = defineEmits(['close'])
const router = useRouter()
const store = useNotificationStore()

// 열릴 때마다 서버에서 최신 목록을 가져온다
store.fetch()

// 드롭다운은 최근 4개까지만 보여준다
// (전체 목록과 읽지 않음 필터는 알림 페이지에서)
const visible = computed(() => store.items.slice(0, 4))

function onRowClick(item) {
  // 안 읽은 알림일 때만 읽음 API 가 나간다 (스토어에서 걸러줌)
  store.markRead(item.id)
  // 갈 곳이 정해진 알림이면 그 화면으로 옮긴다 (예: 분석 완료 → 결과 화면)
  if (item.to) {
    emit('close')
    router.push(item.to)
  }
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
      <!-- 안 읽은 게 있을 때만 살아나는 전체 읽기 -->
      <button
        type="button"
        class="read-all"
        :disabled="store.unreadCount === 0"
        @click="store.markAllRead()"
      >
        전체 읽기
      </button>
    </div>

    <div class="divider" />

    <!--
      대화 분석 진행 중 — 맨 위 고정.
      비동기로 돌아가므로 기다리는 화면 대신 여기서 진행률을 본다.
    -->
    <div v-if="store.analysis.running" class="pinned">
      <!-- 일반 알림 줄과 같은 아이콘 원 (분석 알림은 📊) -->
      <span class="icon-circle violet" aria-hidden="true">📊</span>

      <div class="pin-body">
        <p class="pin-title">대화 분석이 진행중이에요</p>

        <div class="gauge-row">
          <div class="gauge">
            <div class="gauge-fill" :style="{ width: `${store.analysis.progress}%` }" />
          </div>
          <span class="gauge-percent">{{ Math.round(store.analysis.progress) }}%</span>
        </div>

        <p class="pin-note">끝나면 알림으로 알려드려요. 다른 화면을 봐도 계속 진행돼요.</p>
      </div>

      <!-- 오른쪽에서 빙글빙글 도는 로딩 아이콘 -->
      <span
        class="pin-spinner"
        role="progressbar"
        :aria-valuenow="Math.round(store.analysis.progress)"
        aria-valuemin="0"
        aria-valuemax="100"
        aria-label="대화 분석 진행률"
      />
    </div>

    <!-- NotificationRow (289:1283) — 본문 버튼 + 삭제 버튼을 나란히 -->
    <div v-for="n in visible" :key="n.id" class="row" :class="{ unread: n.unread }">
      <button type="button" class="row-main" @click="onRowClick(n)">
        <span class="icon-circle" :class="n.tone">{{ n.icon }}</span>
        <span class="text-col">
          <span class="row-title">{{ n.title }}</span>
          <!--
            제목만으로는 "누가·무엇을" 이 빠진다. 서버가 그 문장을 content 로
            같이 보내므로 제목 아래에 둔다.
            여기는 훑어보는 곳이라 한 줄로 자른다 (전문은 알림 페이지에서 본다).
          -->
          <span v-if="n.content" class="row-content">{{ n.content }}</span>
          <span class="row-time">{{ n.time }}</span>
        </span>
        <span v-if="n.unread" class="unread-dot" aria-label="읽지 않음" />
      </button>
      <button type="button" class="row-x" aria-label="알림 삭제" @click="store.remove(n.id)">
        ×
      </button>
    </div>

    <p v-if="visible.length === 0" class="empty">
      {{ store.error ?? '새 알림이 없어요' }}
    </p>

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

/* ── 대화 분석 진행 중 (맨 위 고정) ─────────────── */
.pinned {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 20px;
  /* 고정 줄이라는 게 보이도록 연한 보라 바탕 */
  background: var(--dm-surface-violet-12);
  border-bottom: 1px solid var(--dm-border-violet-40);
}
/* 아이콘 원은 일반 알림 줄과 같은 모양(.icon-circle)을 쓴다 */
.pin-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.pin-title {
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

/* 진행률 게이지바 */
.gauge-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.gauge {
  flex: 1;
  min-width: 0;
  height: 8px;
  border-radius: 999px;
  background: var(--dm-white-70);
  overflow: hidden;
}
.gauge-fill {
  height: 8px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
.gauge-percent {
  flex-shrink: 0;
  min-width: 34px;
  font-size: 12px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  text-align: right;
}
.pin-note {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 오른쪽에서 계속 도는 로딩 아이콘 */
.pin-spinner {
  flex-shrink: 0;
  align-self: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  border: 2px solid var(--dm-surface-violet-18);
  border-top-color: var(--dm-brand-purple);
  animation: pinSpin 0.9s linear infinite;
}
@keyframes pinSpin {
  to {
    transform: rotate(1turn);
  }
}

@media (prefers-reduced-motion: reduce) {
  .pin-spinner {
    animation: none;
  }
  .gauge-fill {
    transition: none;
  }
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

.divider {
  height: 1px;
  width: 100%;
  background: var(--dm-surface-violet-12);
}

/* 전체 읽기 (안 읽은 게 없으면 흐려진다) */
.read-all {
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

/* 알림 행 (289:1283) — 본문 버튼과 삭제 버튼이 나란히 놓인다 */
.row {
  display: flex;
  align-items: center;
  width: 100%;
  padding-right: 8px;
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
.row-main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 4px 12px 20px;
  border: none;
  background: transparent;
  text-align: left;
  font-family: inherit;
  cursor: pointer;
}
/* 알림 삭제 x */
.row-x {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  flex-shrink: 0;
  border: none;
  border-radius: 50%;
  background: transparent;
  font-size: 16px;
  line-height: 1;
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    background 0.15s,
    color 0.15s;
}
.row-x:hover {
  background: var(--dm-surface-violet-18);
  color: var(--dm-text-heading);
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
.icon-circle.blue {
  background: rgba(185, 167, 245, 0.28);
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
/* 제목보다 작고 옅게. 길면 한 줄에서 잘린다 */
.row-content {
  font-size: 12.5px;
  line-height: 17px;
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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
