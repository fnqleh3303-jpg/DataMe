// ────────────────────────────────────────────────────────────
// 알림 스토어 — 헤더 드롭다운과 알림 전체보기 페이지가 같이 쓴다.
// 한쪽에서 읽음 처리하면 다른 쪽에도 바로 반영된다.
// 데이터는 시안(Figma 284:1260) 속 더미 — API 연결 시 교체.
//
// 대화 분석은 비동기로 돌아간다. 그래서 기다리는 화면 대신
// 여기 analysis 상태를 두고, 알림 드롭다운 맨 위에 고정으로 보여준다.
// ────────────────────────────────────────────────────────────

import { ref, computed } from 'vue'
import { defineStore } from 'pinia'

export const useNotificationStore = defineStore('notifications', () => {
  // tone: 아이콘 원 배경색 (violet | mint | coral)
  // group: 시간 그룹 ('today' | 'earlier')
  const items = ref([
    {
      id: 1,
      icon: '💬',
      tone: 'violet',
      title: '민주님이 답장을 보냈어요',
      time: '방금',
      unread: true,
      group: 'today',
    },
    {
      id: 2,
      icon: '📊',
      tone: 'violet',
      title: '성향 분석이 완료됐어요',
      time: '10분 전',
      unread: true,
      group: 'today',
    },
    {
      id: 3,
      icon: '👀',
      tone: 'mint',
      title: '김서연님이 내 프로필을 봤어요',
      time: '1시간 전',
      unread: false,
      group: 'today',
    },
    {
      id: 4,
      icon: '🔓',
      tone: 'coral',
      title: '이준호님이 공개 대화를 요청했어요',
      time: '어제',
      unread: false,
      group: 'earlier',
    },
    {
      id: 5,
      icon: '✦',
      tone: 'violet',
      title: 'Relationship Prism 업데이트가 도착했어요',
      time: '3일 전',
      unread: false,
      group: 'earlier',
    },
    {
      id: 6,
      icon: '🤝',
      tone: 'mint',
      title: '박지훈님과 친구가 되었어요',
      time: '1주 전',
      unread: false,
      group: 'earlier',
    },
  ])

  const unreadCount = computed(() => items.value.filter((n) => n.unread).length)

  function markRead(id) {
    const item = items.value.find((n) => n.id === id)
    if (item) item.unread = false
    // TODO: 읽음 처리 API 연결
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
    // 다 끝나면 보통 알림 하나를 맨 위에 남긴다
    items.value.unshift({
      id: Math.max(0, ...items.value.map((n) => n.id)) + 1,
      icon: '📊',
      tone: 'violet',
      title: '대화 분석이 끝났어요. 결과를 확인해 보세요',
      time: '방금',
      unread: true,
      group: 'today',
      to: '/analysis-done',
    })
  }

  return {
    items,
    unreadCount,
    markRead,
    analysis,
    startAnalysis,
    setProgress,
    finishAnalysis,
  }
})
