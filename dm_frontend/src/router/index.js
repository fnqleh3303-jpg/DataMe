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
      path: '/chat',
      name: 'chat-self',
      // 나 자신과 대화 (내 AI 와 채팅)
      component: () => import('@/views/ChatSelfView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/messages',
      name: 'messages',
      // 메시지함 (받은 대화 = 남이 내 AI 와 / 보낸 대화 = 내가 남의 AI 와)
      component: () => import('@/views/ChatInboxView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/share-requests',
      name: 'share-requests',
      // 공개 요청 (보낸/받은 대화 공개 요청 목록)
      component: () => import('@/views/ShareRequestsView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/notifications',
      name: 'notifications',
      // 알림 전체보기 (헤더 벨 드롭다운의 "모든 알림 보기")
      component: () => import('@/views/NotificationsView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/profile',
      name: 'profile',
      // 내 프로필 (종합 / 관계별)
      component: () => import('@/views/ProfileView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/history',
      name: 'history-compare',
      // 이전 기록 비교 (프로필 헤더의 "이전 기록 비교하기")
      component: () => import('@/views/HistoryCompareView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/word-habit',
      name: 'word-habit',
      // 말습관 상세
      component: () => import('@/views/WordHabitDetailView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/friend-me',
      name: 'friend-me',
      // 친구인 나 상세 (관계별로 늘어나면 파라미터를 받도록 바꾼다)
      component: () => import('@/views/FriendMeDetailView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/spectrum',
      name: 'spectrum',
      // 대화 성향 스펙트럼 상세
      component: () => import('@/views/SpectrumDetailView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/share',
      name: 'share-settings',
      // 내 프로필 공유 설정 (프로필 헤더의 "공유")
      component: () => import('@/views/ShareSettingsView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/friends',
      name: 'friend-list',
      // 내 친구 목록
      component: () => import('@/views/FriendListView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/friends/:id',
      name: 'friend-profile',
      // 내 친구 공개 프로필
      component: () => import('@/views/FriendProfileView.vue'),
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
