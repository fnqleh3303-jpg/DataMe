// ────────────────────────────────────────────────────────────
// 대화 공개 요청 API (백엔드 public-request-controller)
//
//   · POST   /persona-chats/{chatId}/public-requests  — 요청 보내기
//   · GET    /public-requests/received                — 받은 요청
//   · GET    /public-requests/sent                    — 보낸 요청
//   · POST   /public-requests/{id}/approve            — 승인
//   · POST   /public-requests/{id}/reject             — 거절
//   · DELETE /public-requests/{id}                    — 보낸 요청 취소
//
// ⚠️ 응답(PublicRequestInfoResponseDto)에는 상대 "이름" 이 없다.
//    requesterId · approverId 만 오므로, 화면에서 이름이 필요하면
//    친구 AI 대화 목록(GET /persona-chats)의 partner 정보와 맞춰 써야 한다.
// ────────────────────────────────────────────────────────────

import { api } from './client'

/**
 * 공개 요청 보내기 — POST /persona-chats/{chatId}/public-requests
 *
 * @param {number}  chatId          공개하려는 친구 AI 대화 id
 * @param {object}  options
 * @param {number}  options.approverId      승인해줄 사람(상대) userId
 * @param {'message'|'period'} options.scopeType  고른 범위의 종류
 * @param {boolean} options.isAnonymous     내 이름을 숨길지
 * @param {number}  options.startMessageId  범위 시작 메시지 id
 * @param {number}  options.endMessageId    범위 끝 메시지 id
 * @returns {Promise<object>} 만들어진 요청 정보
 */
export async function createPublicRequest(
  chatId,
  { approverId, scopeType, isAnonymous, startMessageId, endMessageId },
) {
  const body = await api.post(`/persona-chats/${chatId}/public-requests`, {
    approverId,
    scopeType,
    isAnonymous,
    startMessageId,
    endMessageId,
  })
  return body.data
}

/** 받은 요청 — GET /public-requests/received */
export async function getReceivedRequests() {
  const body = await api.get('/public-requests/received')
  return body.data ?? []
}

/** 보낸 요청 — GET /public-requests/sent */
export async function getSentRequests() {
  const body = await api.get('/public-requests/sent')
  return body.data ?? []
}

/** 승인 — POST /public-requests/{id}/approve */
export async function approveRequest(requestId) {
  const body = await api.post(`/public-requests/${requestId}/approve`)
  return body.data
}

/** 거절 — POST /public-requests/{id}/reject */
export async function rejectRequest(requestId) {
  const body = await api.post(`/public-requests/${requestId}/reject`)
  return body.data
}

/** 보낸 요청 취소 — DELETE /public-requests/{id} */
export function cancelRequest(requestId) {
  return api.delete(`/public-requests/${requestId}`)
}
