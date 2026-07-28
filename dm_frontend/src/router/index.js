// ────────────────────────────────────────────────────────────
// 라우터 = "길 안내판"
// 어떤 주소(path)로 들어오면 어떤 페이지(view)를 보여줄지 연결한다.
// ────────────────────────────────────────────────────────────

import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '@/views/HomeView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
    },
    {
      path: '/about',
      name: 'about',
      // lazy-load: 이 페이지는 실제로 방문할 때만 불러온다 (초기 로딩 가벼워짐)
      component: () => import('@/views/AboutView.vue'),
    },
  ],
})

// 예) 로그인 안 한 사용자 막기 같은 건 여기서 처리한다:
// router.beforeEach((to, from) => { ... })

export default router
