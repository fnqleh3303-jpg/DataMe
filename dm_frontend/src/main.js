import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import { useNotificationStore } from './stores/notifications'
import { useToastStore } from './stores/toast'

const app = createApp(App)

app.use(createPinia())
app.use(router)

const auth = useAuthStore()

/*
  새로고침해도 로그인이 유지되도록 액세스 토큰을 되살린다.
  (끝나기를 기다리지 않는다 — 화면은 먼저 뜨고, 실패하면 로그아웃 처리됨)

  소셜 로그인에서 돌아온 길이면 restore() 가 알려준다. 그때는 화면을 옮겨야
  한다. 백엔드가 되돌려보내는 곳(success-url)은 인트로(/)인데, 그 주소로
  들어오는 순간에는 아직 로그인 상태가 아니라서 라우터 가드의
  "로그인했으면 /home 으로" 규칙이 걸리지 않고 인트로가 그대로 남는다.
*/
auth.restore().then(({ social, ok, redirect }) => {
  if (!social) return

  if (ok) {
    router.replace(redirect || '/home')
    return
  }

  // 카카오가 동의를 거부했거나 서버에서 실패한 경우 (failure-url = /login)
  useToastStore().show('소셜 로그인에 실패했어요. 다시 시도해주세요')
})

/*
  분석 중에 새로고침하면 진행률 표시가 사라진다.
  진행 중이던 jobId 를 기억해 두었다가 다시 상태를 물어 이어서 보여준다.
  (토큰이 아직 안 살아났으면 첫 요청은 실패하지만, 3초 뒤 다시 물으므로 곧 이어진다)
*/
if (auth.isLoggedIn) useNotificationStore().resumeAnalysis()

app.mount('#app')
