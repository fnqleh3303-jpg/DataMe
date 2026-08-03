// ────────────────────────────────────────────────────────────
// 인증 API 모음 (백엔드 user-auth-controller 와 1:1 대응)
//
// 서버 응답은 모두 { code, message, data } 봉투에 싸여 오는데,
// 여기서 data 만 꺼내 돌려준다. 실패하면 client.js 가 ApiError 를
// 던지므로 호출하는 쪽에서 try/catch 로 잡아 안내문을 띄우면 된다.
// ────────────────────────────────────────────────────────────

import { api } from './client'

/**
 * 로그인 — POST /auth/login
 * @returns {Promise<{accessToken: string, tokenType: string, expiresIn: number, userId: number}>}
 */
export async function login(email, password) {
  const body = await api.post('/auth/login', { email, password })
  return body.data
}

/** 로그아웃 — POST /auth/logout (서버가 리프레시 토큰 쿠키를 지운다) */
export function logout() {
  return api.post('/auth/logout')
}

/** 회원가입 — POST /auth/sign-up (nickname 은 선택) */
export function signUp({ name, nickname, email, password }) {
  return api.post('/auth/sign-up', {
    name,
    email,
    password,
    // 비워두면 서버가 이름으로 설정하도록 아예 보내지 않는다
    ...(nickname ? { nickname } : {}),
  })
}

/** 이메일 인증번호 발송 — POST /auth/email-verifications */
export function sendEmailCode(email) {
  return api.post('/auth/email-verifications', { email })
}

/** 이메일 인증번호 확인 — POST /auth/email-verifications/confirm */
export function confirmEmailCode(email, code) {
  return api.post('/auth/email-verifications/confirm', { email, code })
}

/** 닉네임 사용 가능 검사 — POST /auth/nickname-validation (중복이면 에러) */
export function validateNickname(nickname) {
  return api.post('/auth/nickname-validation', { nickname })
}

/** 비밀번호 재설정 메일 요청 — POST /auth/password-resets (비밀번호 찾기) */
export function requestPasswordReset(email) {
  return api.post('/auth/password-resets', { email })
}

/** 비밀번호 변경 — PATCH /auth/password-resets (로그인한 상태에서) */
export function changePassword(currentPassword, newPassword) {
  return api.patch('/auth/password-resets', { currentPassword, newPassword })
}
