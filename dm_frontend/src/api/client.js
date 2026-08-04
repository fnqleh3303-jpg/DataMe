// ────────────────────────────────────────────────────────────
// API 클라이언트 = "서버랑 통화하는 전화기"
//
// 서버 주소/공통 헤더/에러 처리를 여기 한 곳에 몰아넣고,
// 다른 파일에서는 이 request 함수만 가져다 쓴다.
//
// 인증 방식 (백엔드 user-auth-controller 기준)
//   · 액세스 토큰 — 로그인하면 받아서 이 파일의 메모리에만 둔다.
//     (localStorage 에 두면 스크립트 삽입 공격에 통째로 털릴 수 있어서)
//     모든 요청에 Authorization: Bearer ... 로 자동으로 붙는다.
//   · 리프레시 토큰 — 백엔드가 HttpOnly 쿠키로 관리한다. 그래서 모든
//     요청을 credentials: 'include' 로 보낸다. (쿠키를 실어 보내려고)
//   · 액세스 토큰이 만료돼 401 이 오면 → /auth/token/refresh 로 한 번
//     재발급받고 → 원래 요청을 다시 보낸다. (아래 request 참고)
// ────────────────────────────────────────────────────────────

import { env } from '@/config/env'

// ── 액세스 토큰 (메모리 보관 — 새로고침하면 사라지고 refresh 로 되살린다)
let accessToken = null

export function setAccessToken(token) {
  accessToken = token
}

/*
  SSE(스트리밍) 요청처럼 이 파일의 request 를 못 쓰는 곳에서
  Authorization 헤더를 직접 만들 때만 쓴다. (일반 API 는 api.* 를 쓸 것)
*/
export function authHeader() {
  return accessToken ? { Authorization: `Bearer ${accessToken}` } : {}
}

/**
 * 서버가 실패 응답을 줬을 때 던지는 에러.
 * status(HTTP 코드)와 서버가 보낸 message 를 그대로 들고 있어서
 * 화면에서 "이메일 또는 비밀번호를 확인해주세요" 같은 안내를 만들 수 있다.
 */
export class ApiError extends Error {
  constructor(status, message) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

/*
  액세스 토큰 재발급 — 여러 요청이 동시에 401 을 맞아도
  재발급 호출은 한 번만 나가도록 진행 중인 약속(promise)을 공유한다.
  성공하면 새 토큰을 저장하고 응답 data({ accessToken, userId ... })를 돌려준다.
  실패(리프레시 토큰도 만료 등)하면 null.
*/
let refreshing = null

export function refreshAccessToken() {
  refreshing ??= fetch(`${env.apiBaseUrl}/auth/token/refresh`, {
    method: 'POST',
    credentials: 'include',
  })
    .then(async (response) => {
      if (!response.ok) return null
      const body = await response.json()
      setAccessToken(body.data?.accessToken ?? null)
      return body.data
    })
    .catch(() => null)
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

/**
 * 공통 요청 함수
 * @param {string} path   - 예: '/auth/login'
 * @param {object} options - fetch 옵션 (method, body 등)
 * @param {boolean} retried - 토큰 재발급 후 다시 시도한 요청인지 (무한 반복 방지)
 */
async function request(path, options = {}, retried = false) {
  const url = `${env.apiBaseUrl}${path}`
  const { headers, ...rest } = options

  /*
    FormData(파일 업로드)면 Content-Type 을 직접 정하지 않는다.
    브라우저가 multipart 경계(boundary)까지 포함해 알아서 붙여야 하기 때문.
  */
  const isFormData = rest.body instanceof FormData

  let response
  try {
    response = await fetch(url, {
      credentials: 'include', // 리프레시 토큰 쿠키를 실어 보낸다
      headers: {
        ...(isFormData ? {} : { 'Content-Type': 'application/json' }),
        ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
        ...headers,
      },
      ...rest,
    })
  } catch {
    // 서버가 꺼져 있거나 인터넷이 끊긴 경우 — fetch 가 응답 없이 실패한다
    throw new ApiError(0, '서버에 연결할 수 없어요. 잠시 후 다시 시도해주세요')
  }

  // 액세스 토큰 만료 → 한 번만 재발급받고 원래 요청을 다시 보낸다
  // (/auth/* 는 로그인·재발급 그 자체라 다시 시도할 게 없다)
  if (response.status === 401 && !retried && !path.startsWith('/auth/')) {
    const renewed = await refreshAccessToken()
    if (renewed) return request(path, options, true)
  }

  // 실패(4xx, 5xx)면 서버가 보낸 message 를 꺼내 에러로 던진다
  if (!response.ok) {
    const text = await response.text()
    let message = text
    try {
      message = JSON.parse(text).message || text
    } catch {
      // JSON 이 아니면 본문 그대로 쓴다
    }
    throw new ApiError(response.status, message || `요청에 실패했어요 (${response.status})`)
  }

  // 본문이 없을 수도 있으니(204 등) 안전하게 처리
  const text = await response.text()
  return text ? JSON.parse(text) : null
}

// 자주 쓰는 메서드를 짧게 쓰라고 미리 감싸둔 것
export const api = {
  get: (path) => request(path),
  post: (path, body) =>
    request(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) }),
  put: (path, body) => request(path, { method: 'PUT', body: JSON.stringify(body) }),
  patch: (path, body) => request(path, { method: 'PATCH', body: JSON.stringify(body) }),
  // 파일 업로드용 — body 로 FormData 를 그대로 받는다
  patchForm: (path, formData) => request(path, { method: 'PATCH', body: formData }),
  delete: (path) => request(path, { method: 'DELETE' }),
}
