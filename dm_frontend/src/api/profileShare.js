// ────────────────────────────────────────────────────────────
// 프로필 공유 API
//
// 두 가지가 짝을 이룬다.
//   1) 내 공개 설정 (로그인 필요) — 어떤 관계를 공개할지 정한다
//        GET   /profile-shares/me
//        PATCH /profile-shares/me
//   2) 공개 프로필 (로그인 없이) — 링크를 받은 사람이 보는 화면
//        GET   /users/{userId}/public-profile?relationId=
//
// 공유 링크는 서버가 만들어 준다 (shareUrl: '/u/123').
// 프론트는 그 앞에 지금 접속한 주소(origin)만 붙여 완성한다.
// ────────────────────────────────────────────────────────────

import { api } from '@/api/client'

// 서버 응답은 { status, message, data } 봉투에 담겨 온다 (client.request 가 그대로 돌려준다)
function unwrap(response) {
  return response?.data ?? null
}

/**
 * 내 공개 설정 — GET /profile-shares/me
 *
 * 설정을 한 번도 저장하지 않았어도 서버가 관계 6종을 전부 비공개로 돌려준다.
 * hasProfile 이 false 인 관계는 분석 결과가 없어 공개할 수 없다.
 *
 * @returns {Promise<{shareUrl: string, relations: Array<{relationId: number, relationType: string, isPublic: boolean, hasProfile: boolean}>}>}
 */
export async function getMyShareSettings() {
  return unwrap(await api.get('/profile-shares/me'))
}

/**
 * 공개 설정 변경 — PATCH /profile-shares/me
 *
 * 보낸 관계만 바뀌고 나머지는 그대로 유지된다.
 * 응답은 GET 과 같은 모양(변경 후 전체 상태)이라 화면을 그대로 갈아끼우면 된다.
 *
 * @param {Array<{relationId: number, isPublic: boolean}>} relations 최대 6개
 */
export async function updateMyShareSettings(relations) {
  return unwrap(await api.patch('/profile-shares/me', { relations }))
}

/**
 * 방문자용 공개 프로필 — GET /users/{userId}/public-profile
 *
 * 로그인 없이 볼 수 있고, 공개된 관계만 내려온다.
 * relationId 를 안 주면 서버가 overall 또는 첫 공개 관계를 골라 준다.
 *
 * @param {number|string} userId
 * @param {number|null} relationId
 */
export async function getPublicProfile(userId, relationId = null) {
  const query = relationId ? `?relationId=${relationId}` : ''
  return unwrap(await api.get(`/users/${userId}/public-profile${query}`))
}
