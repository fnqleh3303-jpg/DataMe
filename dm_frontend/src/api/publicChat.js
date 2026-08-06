// ────────────────────────────────────────────────────────────
// 공개 대화 API (public-chat-controller 와 1:1 대응)
//
//   GET    /users/{userId}/public-chats                  공개 대화 목록
//   GET    /users/{userId}/public-chats/{publicChatId}   그 대화의 메시지
//   DELETE /users/{userId}/public-chats/{publicChatId}   공개 취소 (주인만)
//
// 주인이 승인(APPROVED)한 대화만 나온다. 대기·거절된 대화는 목록에도
// 없고, 목록에 없는 대화의 메시지를 물어보면 빈 배열이 온다.
//
// 조회는 로그인 없이도 볼 수 있는 익명 API 라(@SecurityRequirements) 공유
// 주소(/u/{id})로 처음 들어온 사람에게도 그대로 쓴다.
// 삭제만 로그인이 필요하고, 서버가 로그인한 사람과 userId 가 같은지 본다.
//
// 응답 봉투 { code, message, data } 에서 data 만 꺼내 돌려준다.
// 실패하면 client.js 가 ApiError 를 던진다.
// ────────────────────────────────────────────────────────────

import { api } from './client'

/**
 * 공개 대화 목록
 *
 * ⚠️ 메시지는 안 실려 온다. 상세를 열 때 아래 함수로 따로 받아야 한다.
 * ⚠️ createdAt 은 공개 대화 행이 만들어진 시각(= 공개를 요청한 시각)이다.
 *    승인 시각이 아니므로 승인이 늦어진 대화는 더 오래된 시각으로 보인다.
 *
 * @param {number|string} userId - 프로필 주인 (페르소나 주인)
 * @returns {Promise<Array<{publicChatId: number, relationName: string,
 *   visitorName: string, visitorNickname: string, isAnonymous: boolean,
 *   title: string, summary: string, createdAt: string}>>}
 */
export async function fetchPublicChats(userId) {
  const body = await api.get(`/users/${userId}/public-chats`)
  return body?.data ?? []
}

/**
 * 공개 대화 메시지 — 원본 순서(sequence)대로 온다
 *
 * role 은 'user'(찾아간 사람) 또는 'ai'(주인을 흉내낸 답변) 둘뿐이다.
 * 주인 본인은 이 대화에 글을 쓰지 않는다.
 *
 * @param {number|string} userId
 * @param {number|string} publicChatId
 * @returns {Promise<Array<{sequence: number, role: 'user'|'ai',
 *   content: string, originalCreatedAt: number}>>}
 */
export async function fetchPublicChatMessages(userId, publicChatId) {
  const body = await api.get(`/users/${userId}/public-chats/${publicChatId}`)
  return body?.data ?? []
}

/**
 * 공개 취소 — 공개해 둔 대화를 목록에서 내린다.
 *
 * 내 대화만 지울 수 있다. 남의 userId 로 부르면 서버가 403 을 준다.
 * (PublicChatQueryService.deletePublicChatMessages — 로그인한 사람 ≠ userId 면 FORBIDDEN)
 *
 * @param {number|string} userId        프로필 주인 = 로그인한 나
 * @param {number|string} publicChatId
 */
export function deletePublicChat(userId, publicChatId) {
  return api.delete(`/users/${userId}/public-chats/${publicChatId}`)
}
