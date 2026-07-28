// ────────────────────────────────────────────────────────────
// 라우터 = "길 안내판"
// 어떤 주소(path)로 들어오면 어떤 페이지(view)를 보여줄지 연결한다.
// meta.layout 으로 페이지별 레이아웃을 지정한다. (App.vue 가 읽음)
// ────────────────────────────────────────────────────────────

import { createRouter, createWebHistory } from 'vue-router'
import MainView from '@/views/MainView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'main',
      component: MainView,
      meta: { layout: 'landing' },
    },
    {
      path: '/login',
      name: 'login',
      // lazy-load: 이 페이지는 실제로 방문할 때만 불러온다 (초기 로딩 가벼워짐)
      component: () => import('@/views/LoginView.vue'),
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/RegisterView.vue'),
    },
    {
      path: '/upload',
      name: 'chat-upload',
      // 채팅 데이터 업로드 화면
      component: () => import('@/views/ChatUploadView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/analyzing',
      name: 'analyzing',
      // 분석 진행 중 화면
      component: () => import('@/views/AnalyzingView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/analysis-done',
      name: 'analysis-done',
      // 분석 완료 화면
      component: () => import('@/views/AnalysisDoneView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/analysis-review',
      name: 'analysis-review',
      // 채팅 분석 → 사용자 검토 화면
      component: () => import('@/views/AnalysisReviewView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/about',
      name: 'about',
      component: () => import('@/views/AboutView.vue'),
    },
  ],
})

// 예) 로그인 안 한 사용자 막기 같은 건 여기서 처리한다:
// router.beforeEach((to, from) => { ... })

export default router
