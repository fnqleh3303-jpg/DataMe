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
import * as analysisApi from '@/api/analysis'
import { KEY_BY_TYPE } from '@/api/profile'

/*
  알림 종류별 아이콘·색 — 백엔드 NotificationType 7종과 1:1 이다.
  새 종류가 생기면 여기만 추가하면 된다 (없으면 아래 기본값으로 떨어진다).

  색은 세 갈래로만 쓴다. 아이콘이 주된 구분이고 색은 결만 잡아준다.
    mint   — 잘 풀린 일   coral — 실패·거절   violet/blue — 그 밖의 소식

  누르면 갈 곳은 서버가 준 link 를 toRoute() 로 옮겨 쓴다.
  (분석 완료만 예외 — 아래 fetch() 에서 방금 분석한 관계 프로필로 바꿔 준다)
*/
const TYPE_META = {
  ANALYSIS_COMPLETED: { icon: '📊', tone: 'violet' },
  ANALYSIS_FAILED: { icon: '⚠️', tone: 'coral' },
  // 답해야 할 일이라 눈에 띄는 색으로 둔다
  PUBLIC_REQUEST_PENDING: { icon: '📨', tone: 'blue' },
  PUBLIC_REQUEST_APPROVE: { icon: '✅', tone: 'mint' },
  PUBLIC_REQUEST_REJECT: { icon: '🚫', tone: 'coral' },
  NEW_FOLLOW: { icon: '👋', tone: 'violet' },
  PERSONA_CHAT_STARTED: { icon: '💬', tone: 'blue' },
}
const DEFAULT_META = { icon: '✦', tone: 'violet' }

/*
  백엔드가 보내는 link 를 이 앱의 실제 주소로 맞춘다.

  대부분은 그대로 쓴다 (/profile · /friends/{id} · /public-requests/*).
  /public-requests/* 는 라우터에 /share-requests 로 보내는 길을 따로 뒀다.
  여기서는 그 길로도 안 풀리는 두 가지만 바로잡는다.
*/
function toRoute(link) {
  if (!link) return null

  /*
    분석 실패 알림이 가리키는 /upload 는 없어진 화면이다.
    다시 올려보라는 뜻이므로 분석 구역으로 보낸다.
    (성공 알림은 백엔드가 이미 /profile 을 보내므로 손댈 게 없다)
  */
  if (link === '/upload') return '/#analyze'

  // 친구 AI 대화 알림 — 백엔드는 chatId, /messages 는 chat 으로 읽는다
  return link.replace(/([?&])chatId=/, '$1chat=')
}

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
    /*
      DTO 필드는 boolean isRead 인데, Jackson 이 boolean 게터를 직렬화하면
      보통 read 로 나간다. 서버 설정에 따라 둘 중 무엇이 올지 갈리므로
      양쪽을 다 받고, 아무것도 없으면 안 읽음으로 본다.
    */
    unread: !(dto.isRead ?? dto.read ?? false),
    to: toRoute(dto.link),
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
      items.value = list.map((dto) => {
        const item = toItem(dto)
        /*
          분석 완료 알림은 방금 분석한 관계의 프로필로 보낸다.
          (서버 link 는 종합 프로필(/profile)이라 어느 관계가 새로 분석됐는지
           알려주지 못한다. 관계는 화면이 기억하고 있어서 여기서 붙인다)
        */
        if (dto.type === 'ANALYSIS_COMPLETED') item.to = analysisResultTo.value
        return item
      })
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

  /*
    마지막으로 분석이 끝난 시각(ms). 홈 화면의 분석 카드가 이걸 보고
    "결과 보기"(갓 끝났을 때)와 "새 대화 올리기"(하루 지났을 때)를 가른다.
    새로고침해도 유지되도록 localStorage 에 남긴다.
  */
  const FINISHED_KEY = 'dm.analysisFinishedAt'

  function readFinishedAt() {
    try {
      const saved = Number(localStorage.getItem(FINISHED_KEY))
      return Number.isFinite(saved) && saved > 0 ? saved : null
    } catch {
      return null
    }
  }

  const analysisFinishedAt = ref(readFinishedAt())

  function rememberFinishedAt(at) {
    analysisFinishedAt.value = at
    try {
      if (at) localStorage.setItem(FINISHED_KEY, String(at))
      else localStorage.removeItem(FINISHED_KEY)
    } catch {
      // 시크릿 모드 등 — 이번 세션에서만 유지된다
    }
  }

  /*
    방금 분석한 관계(서버 코드 — friend / romantic …).
    "결과 보기" 를 누르면 이 관계의 프로필로 바로 보내려고 들고 있는다.
    새로고침해도 남아 있어야 해서 완료 시각과 같이 저장한다.
  */
  const RELATION_KEY = 'dm.analysisRelationType'

  function readRelationType() {
    try {
      return localStorage.getItem(RELATION_KEY) || ''
    } catch {
      return ''
    }
  }

  const analysisRelationType = ref(readRelationType())

  function rememberRelationType(type) {
    analysisRelationType.value = type || ''
    try {
      if (type) localStorage.setItem(RELATION_KEY, type)
      else localStorage.removeItem(RELATION_KEY)
    } catch {
      // 시크릿 모드 등 — 이번 세션에서만 유지된다
    }
  }

  /*
    진행률은 서버 상태(JobStatus)를 3초마다 물어 정한다.
    단계마다 목표 퍼센트가 있고, 다음 단계를 기다리는 동안에는 목표 직전까지만
    조금씩 채운다. 그러지 않으면 오래 걸리는 ANALYZING 구간에서 숫자가 멈춰
    "죽은 화면"처럼 보인다.
  */
  // 순서가 곧 진행 순서다 (백엔드 JobStatus 의 progressRank 와 같다)
  const STAGES = [
    ['CREATED', 5],
    ['UPLOADED', 15],
    ['QUEUED', 25],
    ['VALIDATING', 40],
    ['PARSING', 55],
    ['ANALYZING', 75],
    ['REVIEW_REQUIRED', 90],
    ['APPLIED', 97],
    ['COMPLETED', 100],
  ]
  const STAGE_INDEX = new Map(STAGES.map(([name], index) => [name, index]))
  // 이 상태가 오면 더 이상 묻지 않는다 (JobStatus.isTerminal 과 같은 기준)
  const TERMINAL = new Set(['COMPLETED', 'FAILED', 'CANCELLED'])

  const POLL_MS = 3000
  const CREEP_MS = 700
  const CREEP_STEP = 0.6
  // 목표에 닿기 직전까지만 채운다 (도착은 실제 상태가 왔을 때만)
  const CREEP_MARGIN = 2

  const STORAGE_KEY = 'dm.analysisJobId'

  let pollTimer = null
  let creepTimer = null
  /*
    ceiling = 다음 단계 직전까지. 이 값까지만 야금야금 채운다.
    (지금 단계 값까지만 채우면 도착하자마자 멈춰 죽은 화면처럼 보인다)
  */
  let ceiling = 0

  function stopTicking() {
    clearInterval(pollTimer)
    clearInterval(creepTimer)
    pollTimer = null
    creepTimer = null
  }

  function rememberJob(jobId) {
    try {
      if (jobId) localStorage.setItem(STORAGE_KEY, String(jobId))
      else localStorage.removeItem(STORAGE_KEY)
    } catch {
      // 시크릿 모드 등 — 이번 세션에서만 유지된다
    }
  }

  async function poll(jobId) {
    let status
    try {
      const res = await analysisApi.fetchAnalysisStatus(jobId)
      status = res?.status
    } catch {
      // 일시적인 실패는 넘긴다 (다음 주기에 다시 묻는다)
      return
    }
    if (!status) return

    if (status === 'FAILED' || status === 'CANCELLED') {
      failAnalysis(status)
      return
    }

    const index = STAGE_INDEX.get(status)
    if (index === undefined) return

    // 이 단계의 값으로 올리고(뒤로는 가지 않는다), 다음 단계 직전까지를 채울 상한으로 삼는다
    const reached = STAGES[index][1]
    const next = STAGES[index + 1]?.[1] ?? 100
    analysis.value.progress = Math.max(analysis.value.progress, reached)
    ceiling = Math.max(ceiling, next - CREEP_MARGIN)

    if (TERMINAL.has(status)) finishAnalysis()
  }

  /*
    분석 결과를 보여줄 곳 — 방금 분석한 관계의 내 프로필.
    (예전에는 더미 화면 /analysis-done 으로 보냈다)
  */
  const analysisResultTo = computed(
    () => `/profile?relation=${KEY_BY_TYPE[analysisRelationType.value] ?? 'all'}`,
  )

  /**
   * 분석 진행률 추적 시작.
   * @param {number} jobId  POST /analysis-jobs 가 준 값
   * @param {string} [relationType]  분석한 관계 코드(friend / romantic …)
   */
  function startAnalysis(jobId, relationType) {
    stopTicking()
    if (relationType !== undefined) rememberRelationType(relationType)
    // 첫 응답이 오기 전에도 조금은 움직이도록 QUEUED 직전까지를 상한으로 둔다
    ceiling = STAGES[2][1] - CREEP_MARGIN
    analysis.value = { running: true, progress: 0 }
    if (!jobId) return

    rememberJob(jobId)

    // 다음 단계 직전까지 천천히 채운다 (숫자가 멈춰 보이지 않게)
    creepTimer = setInterval(() => {
      if (analysis.value.progress < ceiling) {
        analysis.value.progress = Math.min(ceiling, analysis.value.progress + CREEP_STEP)
      }
    }, CREEP_MS)

    poll(jobId)
    pollTimer = setInterval(() => poll(jobId), POLL_MS)
  }

  // 새로고침으로 끊긴 추적을 되살린다 (진행 중이던 jobId 를 기억해 둔다)
  function resumeAnalysis() {
    try {
      const saved = localStorage.getItem(STORAGE_KEY)
      if (saved) startAnalysis(Number(saved))
    } catch {
      // localStorage 를 못 읽으면 되살리지 않는다
    }
  }

  function failAnalysis(status) {
    stopTicking()
    rememberJob(null)
    analysis.value = { running: false, progress: 0 }

    items.value.unshift({
      id: `local-${Date.now()}`,
      icon: '⚠️',
      tone: 'coral',
      title:
        status === 'CANCELLED'
          ? '대화 분석이 취소됐어요'
          : '대화 분석에 실패했어요. 파일을 다시 확인해 주세요',
      time: '방금',
      unread: true,
      group: 'today',
      local: true,
    })
  }

  function setProgress(value) {
    const next = Math.min(100, Math.max(0, value))
    analysis.value.progress = next
    if (next >= 100) finishAnalysis()
  }

  function finishAnalysis() {
    stopTicking()
    rememberJob(null)
    analysis.value = { running: false, progress: 100 }
    rememberFinishedAt(Date.now())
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
      to: analysisResultTo.value,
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
    analysisFinishedAt,
    analysisRelationType,
    analysisResultTo,
    startAnalysis,
    resumeAnalysis,
    setProgress,
    finishAnalysis,
  }
})
