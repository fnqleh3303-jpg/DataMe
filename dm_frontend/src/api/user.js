// ────────────────────────────────────────────────────────────
// 회원 정보 API 모음 (백엔드 user-controller 와 1:1 대응)
//
// 응답 봉투 { code, message, data } 에서 data 만 꺼내 돌려준다.
// 실패하면 client.js 가 ApiError 를 던진다.
// ────────────────────────────────────────────────────────────

import { api } from './client'

/**
 * 내 정보 조회 — GET /user/me
 * @returns {Promise<{userImageUrl: string, name: string, nickname: string}>}
 */
export async function getMyInfo() {
  const body = await api.get('/user/me')
  return body.data
}

/**
 * 내 정보 수정 — PATCH /user/me (multipart)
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
  return api.patchForm('/user/me', form)
}

/** 회원 탈퇴 — DELETE /user/me */
export function deleteMe() {
  return api.delete('/user/me')
}
