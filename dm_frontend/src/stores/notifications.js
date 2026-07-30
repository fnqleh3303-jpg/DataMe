// ────────────────────────────────────────────────────────────
// 알림 스토어 — 헤더 드롭다운과 알림 전체보기 페이지가 같이 쓴다.
// 한쪽에서 읽음 처리하면 다른 쪽에도 바로 반영된다.
// 데이터는 시안(Figma 284:1260) 속 더미 — API 연결 시 교체.
// ────────────────────────────────────────────────────────────

import { ref, computed } from 'vue'
import { defineStore } from 'pinia'

export const useNotificationStore = defineStore('notifications', () => {
  // tone: 아이콘 원 배경색 (violet | mint | coral)
  // group: 시간 그룹 ('today' | 'earlier')
  const items = ref([
    { id: 1, icon: '💬', tone: 'violet', title: '민주님이 답장을 보냈어요', time: '방금', unread: true, group: 'today' },
    { id: 2, icon: '📊', tone: 'violet', title: '성향 분석이 완료됐어요', time: '10분 전', unread: true, group: 'today' },
    { id: 3, icon: '👀', tone: 'mint', title: '김서연님이 내 프로필을 봤어요', time: '1시간 전', unread: false, group: 'today' },
    { id: 4, icon: '🔓', tone: 'coral', title: '이준호님이 공개 대화를 요청했어요', time: '어제', unread: false, group: 'earlier' },
    { id: 5, icon: '✦', tone: 'violet', title: 'Relationship Prism 업데이트가 도착했어요', time: '3일 전', unread: false, group: 'earlier' },
    { id: 6, icon: '🤝', tone: 'mint', title: '박지훈님과 친구가 되었어요', time: '1주 전', unread: false, group: 'earlier' },
  ])

  const unreadCount = computed(() => items.value.filter((n) => n.unread).length)

  function markRead(id) {
    const item = items.value.find((n) => n.id === id)
    if (item) item.unread = false
    // TODO: 읽음 처리 API 연결
  }

  return { items, unreadCount, markRead }
})
