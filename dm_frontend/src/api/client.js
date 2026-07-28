// ────────────────────────────────────────────────────────────
// API 클라이언트 = "서버랑 통화하는 전화기"
//
// 서버 주소/공통 헤더/에러 처리를 여기 한 곳에 몰아넣고,
// 다른 파일에서는 이 request 함수만 가져다 쓴다.
//
// 지금은 브라우저 기본 기능인 fetch 로 만들었다. (설치할 것 없음)
// 나중에 axios 로 바꾸고 싶으면 이 파일 내부만 갈아끼우면 됨.
// ────────────────────────────────────────────────────────────

import { env } from '@/config/env'

/**
 * 공통 요청 함수
 * @param {string} path   - 예: '/users/1'
 * @param {object} options - fetch 옵션 (method, body 등)
 */
async function request(path, options = {}) {
  const url = `${env.apiBaseUrl}${path}`

  const response = await fetch(url, {
    headers: {
      'Content-Type': 'application/json',
      // 예) 로그인 토큰이 생기면 여기서 자동으로 붙여준다:
      // Authorization: `Bearer ${localStorage.getItem('accessToken')}`,
      ...options.headers,
    },
    ...options,
  })

  // 응답이 실패(4xx, 5xx)면 에러를 던진다 → 호출한 쪽에서 try/catch 로 잡음
  if (!response.ok) {
    const message = await response.text()
    throw new Error(`API ${response.status}: ${message}`)
  }

  // 본문이 없을 수도 있으니(204 등) 안전하게 처리
  const text = await response.text()
  return text ? JSON.parse(text) : null
}

// 자주 쓰는 메서드를 짧게 쓰라고 미리 감싸둔 것
export const api = {
  get: (path) => request(path),
  post: (path, body) => request(path, { method: 'POST', body: JSON.stringify(body) }),
  put: (path, body) => request(path, { method: 'PUT', body: JSON.stringify(body) }),
  delete: (path) => request(path, { method: 'DELETE' }),
}
