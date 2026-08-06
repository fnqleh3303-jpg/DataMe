// ────────────────────────────────────────────────────────────
// 로그인 상태 저장소
//
// 실제 인증은 이렇게 돌아간다:
//   · 액세스 토큰 — api/client.js 가 메모리에 들고 모든 요청에 붙인다
//   · 리프레시 토큰 — 백엔드가 HttpOnly 쿠키로 관리 (JS 에서 못 읽음)
//   · 여기(localStorage)에는 "로그인했었다"는 표시만 남긴다
//     → 새로고침하면 restore() 가 그 표시를 보고 쿠키로 토큰을 되살린다
//
// 쓰는 곳
//   · 로그인 화면 — login() / 헤더 로그아웃 — logout()
//   · 메인 화면의 "분석 시작하기" — 로그인 안 했으면 로그인 화면으로
//   · 랜딩 헤더 — 로그인 / 로그아웃 중 무엇을 보여줄지 고른다
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import { setAccessToken, refreshAccessToken } from '@/api/client'

const STORAGE_KEY = 'dm.loggedIn'

/*
  ── 소셜 로그인 쪽지 ─────────────────────────
  소셜 로그인은 화면을 통째로 카카오에 넘겼다가 돌려받는다. 돌아오면 앱이
  처음부터 다시 뜨는데, 그때는 아직 위의 "로그인했었다" 표시가 없다.
  (처음 가입한 사람은 특히 없다) 그래서 떠나기 직전에 쪽지를 남겨 두고,
  돌아와서 그 쪽지를 보고 쿠키로 토큰을 되살린다.

  sessionStorage 를 쓴다 — 이 탭에서만, 이번 왕복에만 쓰는 값이라서.
  redirect 는 로그인 전에 가려던 곳이다 (?redirect=/#analyze 같은 것).
*/
const SOCIAL_KEY = 'dm.social.pending'

function writePendingSocial(provider, redirect) {
  try {
    sessionStorage.setItem(SOCIAL_KEY, JSON.stringify({ provider, redirect }))
  } catch {
    /*
      저장이 막혀 있어도 로그인 자체는 진행한다. 돌아왔을 때 쪽지가 없으니
      바로 로그인 상태가 되지는 않지만, 새로고침이나 재시도로 이어진다.
    */
  }
}

/** 쪽지를 읽고 지운다. 한 번만 쓰는 값이라 읽는 즉시 없앤다. */
function takePendingSocial() {
  try {
    const raw = sessionStorage.getItem(SOCIAL_KEY)
    sessionStorage.removeItem(SOCIAL_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function readStored() {
  try {
    return localStorage.getItem(STORAGE_KEY) === '1'
  } catch {
    // 시크릿 모드 등에서 localStorage 가 막혀 있을 수 있다
    return false
  }
}

function writeStored(value) {
  try {
    if (value) localStorage.setItem(STORAGE_KEY, '1')
    else localStorage.removeItem(STORAGE_KEY)
  } catch {
    // 저장이 안 되면 이번 세션에서만 유지된다 (기능은 그대로 동작)
  }
}

export const useAuthStore = defineStore('auth', () => {
  const isLoggedIn = ref(readStored())
  const userId = ref(null)

  /** 로그인 — 실패하면 ApiError 를 그대로 던진다 (화면에서 안내문 처리) */
  async function login(email, password) {
    const data = await authApi.login(email, password)
    setAccessToken(data.accessToken)
    userId.value = data.userId
    isLoggedIn.value = true
    writeStored(true)
  }

  /** 로그아웃 — 서버 호출이 실패해도 이 브라우저에서는 로그아웃시킨다 */
  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // 이미 만료된 세션 등 — 로컬 정리는 그대로 진행
    }
    setAccessToken(null)
    userId.value = null
    isLoggedIn.value = false
    writeStored(false)
  }

  /**
   * 소셜 로그인 시작 — 이 함수는 돌아오지 않는다 (화면이 카카오로 넘어간다).
   *
   * @param {string} provider 'kakao'
   * @param {string} [redirect] 로그인 후 돌아갈 곳 (없으면 홈)
   */
  function startSocialLogin(provider, redirect = '') {
    writePendingSocial(provider, redirect)
    // 여기서 나가면 이 탭의 자바스크립트는 끝난다. 뒤에 코드를 두지 말 것.
    window.location.assign(authApi.socialLoginUrl(provider))
  }

  /**
   * 새로고침 직후 호출된다 (main.js).
   *
   * 두 가지 경우를 함께 처리한다.
   *   · 원래 로그인 상태였다 → "로그인했었다" 표시를 보고 되살린다
   *   · 소셜 로그인에서 방금 돌아왔다 → 쪽지를 보고 되살린다
   * 어느 쪽이든 리프레시 토큰 쿠키로 액세스 토큰을 받아온다.
   * 쿠키마저 없거나 만료됐으면 로그아웃 상태로 정리한다.
   *
   * @returns {Promise<{social: boolean, ok: boolean, redirect: string}>}
   *   social — 소셜 로그인에서 돌아온 길인지 (부르는 쪽이 화면을 옮기거나 안내한다)
   *   ok     — 로그인 상태가 됐는지
   */
  async function restore() {
    const pending = takePendingSocial()
    const social = !!pending
    const redirect = pending?.redirect || ''

    // 표시도 없고 쪽지도 없으면 그냥 로그인 안 한 방문자다 (요청을 아끼려고 여기서 끝낸다)
    if (!isLoggedIn.value && !social) {
      return { social: false, ok: false, redirect: '' }
    }

    const data = await refreshAccessToken()

    if (data) {
      userId.value = data.userId ?? null
      // 소셜 로그인으로 처음 들어온 경우엔 여기서 로그인 상태가 된다
      isLoggedIn.value = true
      writeStored(true)
      return { social, ok: true, redirect }
    }

    isLoggedIn.value = false
    writeStored(false)
    return { social, ok: false, redirect: '' }
  }

  return { isLoggedIn, userId, login, logout, restore, startSocialLogin }
})
