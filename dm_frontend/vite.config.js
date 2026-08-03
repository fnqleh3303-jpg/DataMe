import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    vueDevTools(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },

  /*
    개발 서버 프록시 — 로컬에서 백엔드를 안 띄우고 EC2 백엔드를 쓰기 위한 우회로.

    백엔드에 CORS 설정이 없어서 브라우저가 localhost:5173 → EC2 로 직접
    요청하면 차단된다. 대신 브라우저는 같은 origin 인 /api 로 보내고,
    Vite 개발 서버가 뒤에서 EC2 로 전달한다. (운영과 같은 구조 = CORS 없음,
    /api 경로 리프레시 토큰 쿠키도 그대로 동작)

    .env 의 VITE_API_BASE_URL=/api 와 짝이다.
    로컬 백엔드를 띄워 쓰려면 .env 를 http://localhost:8080 으로 되돌리면 된다.
  */
  server: {
    proxy: {
      '/api': {
        target: 'https://i15b204.p.ssafy.io',
        changeOrigin: true,
      },
    },
  },
})
