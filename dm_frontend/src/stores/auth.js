// ────────────────────────────────────────────────────────────
// 로그인 상태 = "지금 로그인했는지"만 들고 있는 아주 작은 저장소
//
// ⚠️ 아직 백엔드 로그인 API 가 없다. 그래서 지금은 "로그인했다는 표시"만
//    브라우저(localStorage)에 남긴다. 새로 고쳐도 유지되게 하려는 목적이다.
//    API 가 붙으면 login() 안에서 토큰을 받아 저장하도록 바꾸면 된다.
//
// 쓰는 곳
//   · 메인 화면의 "분석 시작하기" — 로그인 안 했으면 로그인 화면으로 보낸다
//   · 랜딩 헤더 — 로그인 / 내 프로필 중 무엇을 보여줄지 고른다
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'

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

  function login() {
    // TODO: 실제 로그인 API 응답(토큰)을 받아 저장하도록 바꾼다
    isLoggedIn.value = true
    writeStored(true)
  }

  function logout() {
    isLoggedIn.value = false
    writeStored(false)
  }

  return { isLoggedIn, login, logout }
})
