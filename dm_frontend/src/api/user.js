// ────────────────────────────────────────────────────────────
// 회원 정보 API 모음 (백엔드 user-controller 와 1:1 대응)
//
// 응답 봉투 { code, message, data } 에서 data 만 꺼내 돌려준다.
// 실패하면 client.js 가 ApiError 를 던진다.
// ────────────────────────────────────────────────────────────

import { api } from './client'

/**
 * 내 정보 조회 — GET /users/me
 * @returns {Promise<{userImageUrl: string, name: string, nickname: string}>}
 */
export async function getMyInfo() {
  const body = await api.get('/users/me')
  return body.data
}

/**
 * 내 정보 수정 — PATCH /users/me (multipart)
 *   · user  — { nickname } JSON 파트
 *   · image — 프로필 사진 파일 (선택, 안 바꾸면 안 보낸다)
 * @param {string} nickname
 * @param {File}   [imageFile]
 */
export function updateMyInfo(nickname, imageFile) {
  const form = new FormData()
  // Spring 의 @RequestPart 가 JSON 으로 읽도록 타입을 명시한 Blob 으로 싣는다
  form.append('user', new Blob([JSON.stringify({ nickname })], { type: 'application/json' }))
  if (imageFile) form.append('image', imageFile)
  return api.patchForm('/users/me', form)
}

/**
 * 프로필 사진 삭제 — DELETE /users/me/image
 *
 * 사진만 지운다 (닉네임 등 나머지 정보는 그대로).
 * 지우고 나면 getMyInfo 의 userImageUrl 이 비어서 기본 이미지가 보인다.
 * 원래 사진이 없었어도 서버가 조용히 성공으로 답한다.
 */
export function deleteMyImage() {
  return api.delete('/users/me/image')
}

/** 회원 탈퇴 — DELETE /users/me */
export function deleteMe() {
  return api.delete('/users/me')
}

/**
 * 사용자 검색 — GET /users/search?keyword=...
 * 이름 또는 닉네임으로 찾는다. 나 자신은 결과에서 빠진다(서버 처리).
 *
 * @param {string} keyword
 * @returns {Promise<Array<{userId: number, userImageUrl: string, name: string, nickname: string}>>}
 */
export async function searchUsers(keyword) {
  const body = await api.get(`/users/search?keyword=${encodeURIComponent(keyword)}`)
  return body.data ?? []
}

/*
  ── 팔로우 ──────────────────────────────────
  목록 두 개는 모두 검색과 같은 모양({ userId, userImageUrl, name, nickname })이라
  화면에서 같은 카드 부품을 그대로 쓸 수 있다.
  응답에 "맞팔인지" 는 없으므로, 두 목록을 받아 화면에서 겹치는 사람을 찾는다.
*/

/** 내가 팔로우하는 사람 — GET /users/me/following */
export async function getFollowing() {
  const body = await api.get('/users/me/following')
  return body.data ?? []
}

/** 나를 팔로우하는 사람 — GET /users/me/followers */
export async function getFollowers() {
  const body = await api.get('/users/me/followers')
  return body.data ?? []
}

/** 팔로우 — POST /users/{userId}/follow */
export function followUser(userId) {
  return api.post(`/users/${userId}/follow`)
}

/** 언팔로우 — DELETE /users/{userId}/follow */
export function unfollowUser(userId) {
  return api.delete(`/users/${userId}/follow`)
}

/**
 * 팔로워 삭제 — DELETE /users/{userId}/follow/ban
 *
 * 그 사람이 나를 팔로우한 관계를 지운다. 언팔로우와 방향이 반대다.
 *   · unfollowUser(3) — 내가 3번을 팔로우한 것을 지운다
 *   · banFollower(3)  — 3번이 나를 팔로우한 것을 지운다
 *
 * 상대가 이미 나를 팔로우하지 않으면 400("이미 언팔로우한 사용자입니다.")이 온다.
 */
export function banFollower(userId) {
  return api.delete(`/users/${userId}/follow/ban`)
}

/*
  ── 친구 프로필 갱신 로그 ─────────────────────
  내가 팔로우하는 사람들이 프로필을 새로 만들거나 갱신한 기록이다
  (ProfileUpdateLogRepository.findLatestLogsOfFollowing — 팔로우한 사람만 나온다).

  log 는 서버가 이미 문장으로 만들어 준다.
    "민서 님이 (친구) 관계가 갱신됐어요." · "민서 님이 새 관계(연인)를 채웠어요."
*/

/**
 * 프로필 갱신 로그 — GET /users/profile-update-log?limit=N
 *
 * @param {number} limit 몇 건까지 (1 이상, 서버가 필수로 받는다)
 * @returns {Promise<Array<{profileUpdateLogId: number, userId: number,
 *   userImageUrl: string|null, name: string, relationId: number,
 *   log: string, createdAt: string}>>}
 */
export async function getProfileUpdateLog(limit = 6) {
  const body = await api.get(`/users/profile-update-log?limit=${limit}`)
  return body.data ?? []
}
