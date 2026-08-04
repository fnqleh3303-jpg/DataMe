import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import { useNotificationStore } from './stores/notifications'

const app = createApp(App)

app.use(createPinia())
app.use(router)

const auth = useAuthStore()

// 새로고침해도 로그인이 유지되도록 액세스 토큰을 되살린다
// (끝나기를 기다리지 않는다 — 화면은 먼저 뜨고, 실패하면 로그아웃 처리됨)
auth.restore()

/*
  분석 중에 새로고침하면 진행률 표시가 사라진다.
  진행 중이던 jobId 를 기억해 두었다가 다시 상태를 물어 이어서 보여준다.
  (토큰이 아직 안 살아났으면 첫 요청은 실패하지만, 3초 뒤 다시 물으므로 곧 이어진다)
*/
if (auth.isLoggedIn) useNotificationStore().resumeAnalysis()

app.mount('#app')
