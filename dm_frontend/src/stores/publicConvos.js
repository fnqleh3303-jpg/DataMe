// ────────────────────────────────────────────────────────────
// 공개된 대화 (GET /users/{userId}/public-chats)
//
// 세 화면이 같이 쓴다.
//   · 5-1. 내 프로필 (/profile)        — 맨 아래 "공개한 대화" (주인 = 나)
//   · 9.   공유 설정 (/share)          — 상대가 보는 모습 미리보기 (주인 = 나)
//   · 8-2. 공개 프로필 (/friends/:id · /u/:id) — 주인 = 그 사람
// 한쪽에만 두면 화면끼리 목록이 어긋나므로 여기로 모았다.
//
// 주인이 한 명씩 바뀌므로 "지금 보고 있는 주인(ownerId)" 하나만 들고 있는다.
// 화면에 들어갈 때 load(userId) 를 부르면 된다.
//
// 목록 응답에는 메시지가 없다. 상세를 열 때 loadMessages(convo) 로
// 그 대화만 따로 받아 convo.messages 에 채운다.
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'
import { deletePublicChat, fetchPublicChats, fetchPublicChatMessages } from '@/api/publicChat'

/*
  관계 이름 → 관계 탭 키 (view)
  대화를 시작할 때 고르는 다섯 가지는 그대로 옮긴다.
  ⚠️ relationName 은 자유 입력이라("대학 동기" 같은 메모) 다섯 가지에
     없는 값이 올 수 있다. 어느 탭에도 못 넣으므로 '기타'로 본다.
*/
const KEY_BY_RELATION_NAME = {
  친구: 'friend',
  연인: 'lover',
  가족: 'family',
  동료: 'coworker',
  기타: 'etc',
}

/*
  목록 카드 왼쪽의 파스텔 원.
  서버가 아이콘·색을 주지 않아서 대화 id 로 고르게 나눈다.
  (id 로 정하므로 다시 받아와도 같은 대화는 같은 모양이다)
*/
const ICONS = ['💬', '📊', '👀', '🌿']
const TONES = ['mint', 'blue', 'violet', 'warm']

/*
  서버가 시각을 두 가지 모양으로 준다. 둘 다 받는다.
    · ISO 문자열 — LocalDateTime ("2026-08-06T09:11:02.273719")
    · epoch ms   — 숫자 (메시지의 originalCreatedAt)
  못 읽으면 null 이다. 부르는 쪽에서 빈 문자열로 바꿔 시각 줄을 감춘다.
*/
function toDate(value) {
  if (value === null || value === undefined || value === '') return null

  if (typeof value === 'number') {
    const date = new Date(value)
    return Number.isNaN(date.getTime()) ? null : date
  }

  /*
    LocalDateTime 은 소수점 아래를 6자리(마이크로초)까지 보낸다.
    자바스크립트 Date 가 표준으로 아는 건 3자리까지라 잘라서 넘긴다.
    ⚠️ LocalDateTime 에는 시간대가 없어서 브라우저 지역 시간으로 읽힌다.
       서버도 사용자도 한국이면 맞지만, 시간대가 붙은 값으로 바뀌면
       그때는 이 함수가 그대로 offset 을 따라간다.
  */
  const date = new Date(String(value).replace(/(\.\d{3})\d+/, '$1'))
  return Number.isNaN(date.getTime()) ? null : date
}

/** 말풍선 옆 시각 — '오후 2:05' */
function formatClock(value) {
  const date = toDate(value)
  if (!date) return ''
  const hour = date.getHours()
  const minute = String(date.getMinutes()).padStart(2, '0')
  return `${hour < 12 ? '오전' : '오후'} ${hour % 12 || 12}:${minute}`
}

/** 카드 오른쪽 시각 — '방금' · '32분 전' · '3시간 전' · '어제' · '4일 전' · '8월 6일' */
function formatWhen(value) {
  const date = toDate(value)
  if (!date) return ''

  // 서버 시계가 조금 앞서 있으면 분이 음수가 되는데, 그때도 '방금'이 맞다
  const minutes = Math.floor((Date.now() - date.getTime()) / 60000)
  if (minutes < 1) return '방금'
  if (minutes < 60) return `${minutes}분 전`

  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}시간 전`

  const days = Math.floor(hours / 24)
  if (days === 1) return '어제'
  if (days < 7) return `${days}일 전`

  return `${date.getMonth() + 1}월 ${date.getDate()}일`
}

// 서버 DTO → 목록·상세가 쓰는 모양
function toConvo(dto) {
  /*
    익명 대화면 서버가 이름을 '누군가', 닉네임을 '익명'으로 가려서 준다.
    · 익명   — '누군가와 나눈 대화' 로 읽히게 이름 쪽을 쓴다
    · 실명   — visitorName 은 실명이라 아무나 볼 수 있는 화면에 두지 않는다.
               다른 화면들(내 채팅)처럼 닉네임을 보여준다.
  */
  const visitor = (dto.isAnonymous ? dto.visitorName : dto.visitorNickname) || '익명'
  const slot = Number(dto.publicChatId) % ICONS.length

  return {
    id: dto.publicChatId,
    icon: ICONS[slot],
    tone: TONES[slot],
    title: dto.title || '공개된 대화',
    desc: dto.summary || '',
    // 이 대화를 어느 관계로 나눴는지 (배지·태그에 그대로 쓴다)
    relationName: dto.relationName || '',
    // 관계 탭 필터용 키
    view: KEY_BY_RELATION_NAME[dto.relationName] ?? 'etc',
    // 이 AI 를 찾아가 이야기한 사람
    visitor,
    tags: dto.relationName ? [dto.relationName] : [],
    /*
      ⚠️ createdAt 은 공개 대화 행이 만들어진 시각, 즉 "공개를 요청한" 시각이다
         (@CreationTimestamp). 승인이 늦어진 대화는 실제로 공개된 시점보다
         오래된 시각이 뜬다. 승인 시각을 따로 주기로 정해지면 그 필드로 바꾼다.
      아직 필드가 안 실려 와도 빈 문자열이 되어 시각 줄이 감춰진다.
    */
    time: formatWhen(dto.createdAt),
    // 아래 세 개는 상세를 열 때 채운다 (messages 가 null 이면 아직 안 받은 것)
    messages: null,
    loadingMessages: false,
    messagesError: '',
  }
}

function toMessage(dto) {
  return {
    /*
      AI 답변이 프로필 주인 쪽이다 (주인 본인은 이 대화에 글을 쓰지 않는다).
      말풍선을 오른쪽에 붙일지 정하는 값이라 이름을 그대로 뒀다.
    */
    me: dto.role === 'ai',
    text: dto.content,
    at: formatClock(dto.originalCreatedAt),
  }
}

export const usePublicConvoStore = defineStore('publicConvos', () => {
  // 지금 보고 있는 주인 (내 프로필이면 내 userId)
  const ownerId = ref(null)
  const convos = ref([])
  const loading = ref(false)
  const error = ref('')

  function reset() {
    ownerId.value = null
    convos.value = []
    loading.value = false
    error.value = ''
  }

  /** 이 사람이 공개한 대화 목록을 받아온다. */
  async function load(userId) {
    const id = Number(userId)
    if (!id) {
      reset()
      return
    }

    // 다른 사람 화면으로 옮겼는데 앞사람 목록이 잠깐 비치면 안 된다
    if (ownerId.value !== id) convos.value = []
    ownerId.value = id
    loading.value = true
    error.value = ''

    try {
      const list = await fetchPublicChats(id)
      // 기다리는 동안 다른 사람으로 넘어갔으면 늦게 온 응답은 버린다
      if (ownerId.value !== id) return
      convos.value = list.map(toConvo)
    } catch (caught) {
      if (ownerId.value !== id) return
      convos.value = []
      error.value = caught?.message ?? '공개 대화를 불러오지 못했어요.'
    } finally {
      if (ownerId.value === id) loading.value = false
    }
  }

  /**
   * 상세를 열 때 그 대화의 메시지를 받아온다.
   * 한 번 받으면 다시 받지 않는다 (같은 대화를 여닫아도 요청은 한 번).
   */
  async function loadMessages(convo) {
    if (!convo || convo.messages || convo.loadingMessages) return

    convo.loadingMessages = true
    convo.messagesError = ''
    try {
      convo.messages = (await fetchPublicChatMessages(ownerId.value, convo.id)).map(toMessage)
    } catch (caught) {
      convo.messagesError = caught?.message ?? '대화 내용을 불러오지 못했어요.'
    } finally {
      convo.loadingMessages = false
    }
  }

  /*
    공개 취소 — 내 대화만 지울 수 있다 (서버가 로그인한 사람과 ownerId 를 비교).
    기다리게 하지 않으려고 먼저 목록에서 지우고 API 를 보내고, 실패하면 되돌린다.

    @returns {Promise<string>} 빈 문자열이면 성공, 아니면 안내할 사유
  */
  async function remove(convoId) {
    const id = Number(convoId)
    const index = convos.value.findIndex((convo) => convo.id === id)
    if (index < 0) return ''

    const [removed] = convos.value.splice(index, 1)
    const owner = ownerId.value

    try {
      await deletePublicChat(owner, id)
      return ''
    } catch (caught) {
      // 되돌린다 (원래 자리 그대로)
      if (ownerId.value === owner) convos.value.splice(index, 0, removed)
      if (caught?.status === 403) return '내가 공개한 대화만 내릴 수 있어요.'
      return caught?.message ?? '공개를 취소하지 못했어요.'
    }
  }

  return { ownerId, convos, loading, error, load, loadMessages, remove, reset }
})
