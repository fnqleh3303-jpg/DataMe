import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'

const app = createApp(App)

app.use(createPinia())
app.use(router)

// 새로고침해도 로그인이 유지되도록 액세스 토큰을 되살린다
// (끝나기를 기다리지 않는다 — 화면은 먼저 뜨고, 실패하면 로그아웃 처리됨)
useAuthStore().restore()

app.mount('#app')
