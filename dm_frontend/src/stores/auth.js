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

  /*
    새로고침 직후 호출된다 (main.js).
    "로그인했었다" 표시가 있으면 리프레시 토큰 쿠키로 액세스 토큰을
    되살리고, 쿠키마저 만료됐으면 로그아웃 상태로 정리한다.
  */
  async function restore() {
    if (!isLoggedIn.value) return
    const data = await refreshAccessToken()
    if (data) {
      userId.value = data.userId ?? null
    } else {
      isLoggedIn.value = false
      writeStored(false)
    }
  }

  return { isLoggedIn, userId, login, logout, restore }
})
