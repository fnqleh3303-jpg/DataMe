// ────────────────────────────────────────────────────────────
// 알림 스토어 — 헤더 드롭다운과 알림 전체보기 페이지가 같이 쓴다.
// 한쪽에서 읽음 처리하면 다른 쪽에도 바로 반영된다.
//
// 백엔드 연결 (notification-controller)
//   · GET    /notifications           — 목록 (fetch)
//   · PATCH  /notifications/{id}/read — 읽음 (안 읽은 알림을 눌렀을 때만)
//   · PATCH  /notifications/read-all  — 전체 읽음
//   · DELETE /notifications/{id}      — 삭제 (행 끝 x 버튼)
//
// 화면 반응이 늦지 않게 전부 "먼저 화면을 바꾸고 API 는 뒤에서" 보낸다.
// API 가 실패하면 목록을 서버 기준으로 다시 맞춘다 (fetch).
//
// 대화 분석은 비동기로 돌아간다. 그래서 기다리는 화면 대신
// 여기 analysis 상태를 두고, 알림 드롭다운 맨 위에 고정으로 보여준다.
// ────────────────────────────────────────────────────────────

import { ref, computed } from 'vue'
import { defineStore } from 'pinia'
import * as notificationApi from '@/api/notification'

// 알림 종류별 아이콘·색 (서버 type 기준 — 새 종류가 생기면 여기만 추가)
const TYPE_META = {
  ANALYSIS_COMPLETED: { icon: '📊', tone: 'violet' },
  ANALYSIS_FAILED: { icon: '⚠️', tone: 'coral' },
}
const DEFAULT_META = { icon: '✦', tone: 'violet' }

// createdAt(ISO) → "방금 / n분 전 / n시간 전 / 어제 / n일 전 / 날짜"
function formatTime(createdAt) {
  const date = new Date(createdAt)
  if (Number.isNaN(date.getTime())) return ''
  const diffMs = Date.now() - date.getTime()
  const minutes = Math.floor(diffMs / 60000)
  if (minutes < 1) return '방금'
  if (minutes < 60) return `${minutes}분 전`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}시간 전`
  const days = Math.floor(hours / 24)
  if (days === 1) return '어제'
  if (days < 7) return `${days}일 전`
  return `${date.getFullYear()}.${String(date.getMonth() + 1).padStart(2, '0')}.${String(date.getDate()).padStart(2, '0')}`
}

// 오늘 온 알림인지 (전체보기 페이지의 오늘/이전 그룹)
function isToday(createdAt) {
  const date = new Date(createdAt)
  const now = new Date()
  return (
    date.getFullYear() === now.getFullYear() &&
    date.getMonth() === now.getMonth() &&
    date.getDate() === now.getDate()
  )
}

// 서버 DTO → 화면용 모양
function toItem(dto) {
  const meta = TYPE_META[dto.type] ?? DEFAULT_META
  return {
    id: dto.notificationId,
    icon: meta.icon,
    tone: meta.tone,
    title: dto.title,
    content: dto.content,
    time: formatTime(dto.createdAt),
    group: isToday(dto.createdAt) ? 'today' : 'earlier',
    // ⚠️ 명세(NotificationResponseDto)에 읽음 여부 필드가 없다.
    //    응답에 isRead/read 가 실려 오면 그대로 쓰고, 없으면 안 읽음으로 본다.
    unread: !(dto.isRead ?? dto.read ?? false),
    to: dto.link || null,
  }
}

export const useNotificationStore = defineStore('notifications', () => {
  const items = ref([])
  const loading = ref(false)
  // 목록을 못 불러왔을 때 화면에 보여줄 안내 (null 이면 정상)
  const error = ref(null)

  const unreadCount = computed(() => items.value.filter((n) => n.unread).length)

  /** 서버에서 목록을 새로 가져온다 (드롭다운 열 때 / 페이지 진입 때) */
  async function fetch() {
    if (loading.value) return
    loading.value = true
    try {
      const list = await notificationApi.getNotifications()
      items.value = list.map(toItem)
      error.value = null
    } catch (err) {
      // 로그인 전(401)이면 조용히 빈 목록, 그 밖에는 안내문을 남긴다
      items.value = []
      error.value = err.status === 401 ? null : '알림을 불러오지 못했어요'
    } finally {
      loading.value = false
    }
  }

  /** 읽음 처리 — 안 읽은 알림일 때만 API 를 보낸다 */
  function markRead(id) {
    const item = items.value.find((n) => n.id === id)
    if (!item || !item.unread) return
    item.unread = false
    if (item.local) return // 화면에서만 만든 임시 알림은 서버에 없다
    notificationApi.markNotificationRead(id).catch(() => fetch())
  }

  /** 전체 읽음 — 안 읽은 게 있을 때만 */
  function markAllRead() {
    if (unreadCount.value === 0) return
    items.value.forEach((n) => {
      n.unread = false
    })
    notificationApi.markAllNotificationsRead().catch(() => fetch())
  }

  /** 알림 삭제 (행 끝 x 버튼) */
  function remove(id) {
    const item = items.value.find((n) => n.id === id)
    if (!item) return
    items.value = items.value.filter((n) => n.id !== id)
    if (item.local) return
    notificationApi.deleteNotification(id).catch(() => fetch())
  }

  // ── 대화 분석 (비동기) ──────────────────────────
  /*
    running  : 분석이 돌고 있는지 → 알림 맨 위에 고정으로 뜬다
    progress : 0~100 (게이지바)
  */
  const analysis = ref({ running: false, progress: 0 })

  let timer = null
  const TICK_MS = 600
  const STEP = 5

  function stopTicking() {
    clearInterval(timer)
    timer = null
  }

  /*
    ⚠️ 진행률을 알려주는 백엔드가 아직 없어 시간에 따라 흉내낸다.
       API 가 붙으면 이 타이머를 지우고 서버가 준 진행률을 넣으면 된다.
       (setProgress 를 그대로 쓰면 화면은 고칠 필요가 없다)
  */
  function startAnalysis() {
    analysis.value = { running: true, progress: 0 }
    stopTicking()
    timer = setInterval(() => setProgress(analysis.value.progress + STEP), TICK_MS)
  }

  function setProgress(value) {
    const next = Math.min(100, Math.max(0, value))
    analysis.value.progress = next
    if (next >= 100) finishAnalysis()
  }

  function finishAnalysis() {
    stopTicking()
    analysis.value = { running: false, progress: 100 }
    /*
      분석이 끝나면 서버가 ANALYSIS_COMPLETED 알림을 만든다 → 목록을 다시 가져온다.
      (아직 서버 알림이 안 만들어졌을 때를 대비해 임시 줄을 먼저 끼워 둔다.
       local: true 라 읽음/삭제 API 대상이 아니고, fetch 가 성공하면 서버 목록으로 대체된다)
    */
    items.value.unshift({
      id: `local-${Date.now()}`,
      icon: '📊',
      tone: 'violet',
      title: '대화 분석이 끝났어요. 결과를 확인해 보세요',
      time: '방금',
      unread: true,
      group: 'today',
      to: '/analysis-done',
      local: true,
    })
    fetch()
  }

  return {
    items,
    loading,
    error,
    unreadCount,
    fetch,
    markRead,
    markAllRead,
    remove,
    analysis,
    startAnalysis,
    setProgress,
    finishAnalysis,
  }
})
