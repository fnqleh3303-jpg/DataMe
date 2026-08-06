// ────────────────────────────────────────────────────────────
// 라우터 = "길 안내판"
// 어떤 주소(path)로 들어오면 어떤 페이지(view)를 보여줄지 연결한다.
// meta.layout 으로 페이지별 레이아웃을 지정한다. (App.vue 가 읽음)
// ────────────────────────────────────────────────────────────

import { createRouter, createWebHistory } from 'vue-router'
import MainView from '@/views/MainView.vue'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  /*
    주소에 #구역이름 이 붙어 있으면 그 구역으로 스크롤한다.
    (로그인 후 /#analyze 로 돌아왔을 때 대화 분석 구역으로 바로 내려가도록)
    그 밖에는 뒤로 가기면 원래 위치, 새 화면이면 맨 위.

    ⚠️ 같은 화면에서 물음표 뒤(query)만 바뀔 때는 움직이지 않는다.
       화면들이 "지금 보고 있는 상태"를 주소에 남기느라 router.replace 를 부른다
       (프로필의 관계 탭 ?relation= · 자주 쓰는 단어 개수 ?words= 등).
       이때도 맨 위로 올려버리면 카드를 눌렀는데 화면이 튀어 올라간다.
  */
  scrollBehavior(to, from, savedPosition) {
    if (to.hash) return { el: to.hash, top: 24, behavior: 'smooth' }
    if (to.path === from.path) return false
    if (savedPosition) return savedPosition
    return { top: 0 }
  },

  routes: [
    {
      /*
        인트로(랜딩) — 서비스를 처음 보는 사람 몫이다.
        로그인한 사람은 아래 beforeEach 가 /home 으로 보낸다.
      */
      path: '/',
      name: 'main',
      component: MainView,
      meta: { layout: 'landing', public: true },
    },
    {
      path: '/home',
      name: 'home',
      // 로그인한 사람이 보는 메인 화면 (인트로 대신 여기가 기준)
      component: () => import('@/views/HomeView.vue'),
      meta: { layout: 'app' },
    },
    {
      path: '/login',
      name: 'login',
      // lazy-load: 이 페이지는 실제로 방문할 때만 불러온다 (초기 로딩 가벼워짐)
      component: () => import('@/views/LoginView.vue'),
      meta: { public: true },
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/RegisterView.vue'),
      meta: { public: true },
    },
    {
      path: '/find-password',
      name: 'find-password',
      // 비밀번호 찾기 (로그인 화면의 링크)
      component: () => import('@/views/FindPasswordView.vue'),
      meta: { public: true },
    },
    {
      /*
        채팅 업로드 전용 페이지는 없앴다. 업로드는 메인 화면(/) 의
        대화 분석 구역(#analyze)에서만 한다.
        예전 주소로 들어오면 빈 화면이 뜨지 않게 그 구역으로 보낸다.
      */
      path: '/upload',
      redirect: { path: '/', hash: '#analyze' },
    },
    {
      /*
        분석 대기 화면(/analyzing)도 없앴다. 분석은 비동기로 돌아가므로
        기다리는 화면 대신 헤더 알림 맨 위 고정 줄에서 진행률을 본다.
        예전 주소로 들어오면 메인으로 보낸다.
      */
      path: '/analyzing',
      redirect: '/',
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
      /*
        알림이 보내는 주소를 받아 준다.
        백엔드 PublicRequestNotificationListener 가 /public-requests/sent ·
        /public-requests/received 로 알려 오는데, 이 앱의 화면 이름은
        /share-requests 다. 이름을 맞추는 대신 길을 하나 더 놓았다.
        (이미 나간 알림들도 여기로 들어와야 하므로 프론트에서 받는 편이 안전하다)

        붙어 온 sent / received 는 그대로 탭으로 넘긴다.
      */
      path: '/public-requests/:tab(sent|received)?',
      redirect: (to) => ({
        path: '/share-requests',
        query: to.params.tab ? { tab: to.params.tab } : {},
      }),
    },
    {
      path: '/share-request',
      name: 'share-request-send',
      // 공개 요청 보내기 (메시지함 상세의 "공개 요청하기")
      component: () => import('@/views/ShareRequestSendView.vue'),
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
      path: '/settings/profile',
      name: 'profile-edit',
      // 개인정보 수정 (설정 모달의 "개인정보 수정")
      component: () => import('@/views/ProfileEditView.vue'),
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
      /*
        공유 링크가 열리는 곳. 서버가 주는 shareUrl 이 '/u/{userId}' 라 경로를 맞췄다.
        로그인 없이 봐야 하므로 public 이다. (링크를 받은 사람은 회원이 아닐 수 있다)
      */
      path: '/u/:id',
      name: 'public-profile',
      /*
        공유 링크로 들어와도 앱 안에서 보는 것과 같은 화면을 쓴다.
        (같은 부품이라 주인이 공유 설정에서 본 미리보기와 모습이 어긋나지 않는다)
        로그인 없이 볼 수 있어야 하므로 public 이고, 팔로우·메시지 버튼은
        로그인했을 때만 나온다.
      */
      component: () => import('@/views/FriendProfileView.vue'),
      meta: { public: true, layout: 'app' },
    },
    {
      path: '/about',
      name: 'about',
      component: () => import('@/views/AboutView.vue'),
      meta: { public: true },
    },
  ],
})

/*
  로그인 검사 — meta.public 이 아닌 모든 화면은 로그인이 필요하다.

  "공개 화면에 표시를 다는" 방식으로 뒀다. 반대로 했다면(보호할 화면에만 표시)
  새 화면을 추가하면서 표시를 깜빡했을 때 아무나 들어올 수 있게 된다.
  이 방식이면 깜빡해도 로그인 화면으로 막히므로 안전한 쪽으로 틀린다.

  isLoggedIn 은 localStorage 표시라 새로고침 직후에도 바로 읽을 수 있다.
  (쿠키로 토큰을 되살리는 restore() 는 뒤에서 돌고, 실패하면 로그아웃된다)
*/
router.beforeEach((to) => {
  const auth = useAuthStore()

  /*
    로그인한 사람에게 인트로는 볼 일이 없다 → 메인 화면으로 보낸다.
    인트로에서 분석 구역으로 가려던 경우(#analyze)는 홈에도 같은 구역이
    맨 아래에 있으므로 그 자리로 이어준다.
  */
  if (to.path === '/' && auth.isLoggedIn) {
    return { path: '/home', hash: to.hash || '' }
  }

  if (to.meta.public) return true
  if (auth.isLoggedIn) return true

  // 로그인 후 원래 가려던 곳으로 돌려보낸다
  return { path: '/login', query: { redirect: to.fullPath } }
})

export default router
