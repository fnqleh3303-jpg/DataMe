// ────────────────────────────────────────────────────────────
// 친구 AI 대화 API 모음 (백엔드 "친구 AI 대화" 컨트롤러와 1:1 대응)
//
//   · GET  /persona-chats?type=receive|send   — 대화 목록
//       receive = 내가 주인인 대화 (남이 내 AI 와 나눈 것 = 받은 대화)
//       send    = 내가 방문자인 대화 (내가 남의 AI 와 나눈 것 = 보낸 대화)
//   · GET    /persona-chats/{id}              — 대화 상세 + 메시지
//   · POST   /persona-chats                   — 대화 생성 (상대·관계 지정)
//   · POST   /persona-chats/{id}/messages     — 질문 전송 (SSE 스트리밍)
//   · DELETE /persona-chats/{id}              — 나가기 (내 목록에서만 사라진다)
//
// 답변은 SSE 로 흘러온다 (api/sse.js 가 읽어준다).
// ────────────────────────────────────────────────────────────

import { api } from './client'
import { streamSse } from './sse'

/**
 * 대화 목록 — GET /persona-chats
 * @param {'receive'|'send'} type
 * @param {number} [cursor] - 직전 응답의 nextCursor (다음 페이지)
 * @param {number} [size]
 * @returns {Promise<{items: Array, nextCursor: number|null, hasNext: boolean}>}
 */
export async function getChats(type, cursor, size = 20) {
  const params = new URLSearchParams({ type, size: String(size) })
  if (cursor != null) params.set('cursor', String(cursor))
  const body = await api.get(`/persona-chats?${params}`)
  return body.data ?? { items: [], nextCursor: null, hasNext: false }
}

/** 대화 상세 + 메시지 — GET /persona-chats/{id} */
export async function getChat(personaChatId, limit = 100) {
  const body = await api.get(`/persona-chats/${personaChatId}?limit=${limit}`)
  return body.data
}

/**
 * 나가기 — DELETE /persona-chats/{id}
 *
 * 대화가 지워지는 게 아니라 내 쪽에서만 안 보이게 된다
 * (PersonaChatQueryService.leftChat — 주인/방문자 각각 invisible 로 표시).
 * 그래서 상대는 그대로 볼 수 있고, 나만 목록에서 사라진다.
 * 참여자가 아니면 404 가 온다.
 */
export function leaveChat(personaChatId) {
  return api.delete(`/persona-chats/${personaChatId}`)
}

/**
 * 대화 생성 — POST /persona-chats
 * 상대가 공개한 프로필이 없으면 403, 분석이 안 끝났으면 422 가 온다.
 *
 * @param {object}  options
 * @param {number}  options.ownerId       - 대화할 상대(페르소나 주인) 사용자 ID
 * @param {string}  options.relationName  - 관계 설명 (자연어, 100자 이내)
 * @param {boolean} [options.isCustom]    - 프리셋이 아니라 직접 입력한 관계인지
 * @param {boolean} [options.isAnonymous] - 익명으로 대화할지
 * @returns {Promise<{personaChatId: number, title: string}>}
 */
export async function createChat({ ownerId, relationName, isCustom = true, isAnonymous = false }) {
  const body = await api.post('/persona-chats', {
    ownerId,
    relationName,
    isCustom,
    isAnonymous,
  })
  return body.data
}

/**
 * 질문 전송 + 답변 스트리밍 — POST /persona-chats/{id}/messages
 * 방문자(viewerRole === 'visitor')만 보낼 수 있다.
 *
 * @param {object}   options
 * @param {number}   options.personaChatId
 * @param {string}   options.question
 * @param {function} [options.onAccepted] - (data) 저장된 메시지 식별자
 * @param {function} [options.onToken]    - (text) 답변 조각
 * @param {function} [options.onDone]     - ({content, messageId}) 답변 전문
 * @param {AbortSignal} [options.signal]
 */
export function streamQuestion({ personaChatId, question, onAccepted, onToken, onDone, signal }) {
  return streamSse(
    `/persona-chats/${personaChatId}/messages`,
    { question },
    { onAccepted, onToken, onDone, signal },
  )
}
