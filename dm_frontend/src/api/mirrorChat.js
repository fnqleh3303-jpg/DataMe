// ────────────────────────────────────────────────────────────
// 나와의 AI 채팅 API 모음 (백엔드 mirror-chat 컨트롤러와 1:1 대응)
//
//   · GET    /mirror-chats                 — 이전 대화 목록
//   · GET    /mirror-chats/{id}            — 대화 + 메시지 조회
//   · DELETE /mirror-chats/{id}            — 대화 삭제
//   · POST   /mirror-chats                 — 새 대화 + 최초 질문 (SSE)
//   · POST   /mirror-chats/{id}/messages   — 기존 대화에 질문 (SSE)
//
// 질문 전송 두 개는 답변이 SSE(text/event-stream)로 흘러온다:
//   accepted(새 대화 id) → token(답변 조각, 반복) → done 또는 error
// 읽는 방법은 친구 AI 대화와 같아서 api/sse.js 로 뽑아 두고 같이 쓴다.
// ────────────────────────────────────────────────────────────

import { api } from './client'
import { streamSse } from './sse'

/** 이전 대화 목록 — GET /mirror-chats */
export async function getChats(offset = 0, limit = 20) {
  const body = await api.get(`/mirror-chats?offset=${offset}&limit=${limit}`)
  return body.data ?? []
}

/** 대화 + 메시지 조회 — GET /mirror-chats/{id} */
export async function getChat(mirrorChatId, offset = 0, limit = 100) {
  const body = await api.get(`/mirror-chats/${mirrorChatId}?offset=${offset}&limit=${limit}`)
  return body.data
}

/** 대화 삭제 — DELETE /mirror-chats/{id} */
export function deleteChat(mirrorChatId) {
  return api.delete(`/mirror-chats/${mirrorChatId}`)
}

/**
 * 질문 전송 + 답변 스트리밍.
 * mirrorChatId 가 없으면 새 대화(POST /mirror-chats),
 * 있으면 그 대화에 이어서(POST /mirror-chats/{id}/messages) 보낸다.
 *
 * @param {object}   options
 * @param {number}   [options.mirrorChatId]
 * @param {string}   options.question
 * @param {function} [options.onAccepted] - (data) 새 대화 식별자 이벤트
 * @param {function} [options.onToken]    - (text) 답변 조각이 올 때마다
 * @param {function} [options.onDone]     - ({content, messageId}) 답변 전문
 * @param {AbortSignal} [options.signal]  - 중단용 (화면을 떠날 때 등)
 * @returns {Promise<void>} done 이벤트가 오면 끝난다. error 면 ApiError 를 던진다.
 */
export function streamQuestion({ mirrorChatId, question, onAccepted, onToken, onDone, signal }) {
  const path = mirrorChatId ? `/mirror-chats/${mirrorChatId}/messages` : '/mirror-chats'
  return streamSse(path, { question }, { onAccepted, onToken, onDone, signal })
}
