<!--
  HomeView = 로그인한 사람이 보는 메인 화면 ('/home')

  랜딩(인트로)은 서비스를 처음 보는 사람 몫이고, 로그인하면 이 화면이 기준이 된다.
  라우터가 '/' 로 들어온 로그인 사용자를 여기로 보낸다.

  구성 (위에서 아래로 — 급한 것 · 나 · 친구 순서)
    1. 인사 (이름 + @닉네임 — 프로필 화면과 같은 표기)
    2. 분석 현황 · 답해야 할 공개 요청  (한 줄에 절반씩)
    3. 오늘의 발견 + 내 프로필 완성도
    4. 내 AI 에게 물어볼 오늘의 질문
    5. 오늘의 궁합 추천 + 내 AI 에게 도착한 새 채팅
    6. 친구의 공유 대화 / 친구 프로필 갱신   ⚠️ 백엔드 API 가 없어 더미
    7. 대화 올리기 (#analyze) — 평소에는 접어 두고, "대화 올리기" 를 누르면
       펼쳐지면서 그 자리로 내려간다.

  카드마다 누르면 이미 있는 화면으로 이어진다.
    발견 → /spectrum · 완성도 → /profile · 질문 → /chat · 궁합 → /friends/:id
    새 채팅 → /messages · 공개 요청 → /share-requests · 친구 → /friends

  겉모습은 인트로(랜딩)를 기준으로 맞췄다 — 유리 카드 · 12px 라벨 ·
  굵고 자간 좁은 제목 · 알약 버튼. 이모지 아이콘은 쓰지 않는다.
-->
<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import HomeCard from '@/components/home/HomeCard.vue'
import AnalysisStatusCard from '@/components/home/AnalysisStatusCard.vue'
import TodayInsightCard from '@/components/home/TodayInsightCard.vue'
import ProfileProgressCard from '@/components/home/ProfileProgressCard.vue'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'
import ChatUploadSection from '@/components/upload/ChatUploadSection.vue'
import { getMyInfo } from '@/api/user'
import { fetchRelationProfile, fetchRelationComparison } from '@/api/profile'
import * as personaApi from '@/api/personaChat'
import { fetchRelations, readChatFiles, requestAnalysis } from '@/api/analysis'
import { useNotificationStore } from '@/stores/notifications'
import { useToastStore } from '@/stores/toast'
import { scrollToId } from '@/utils/scroll'

const router = useRouter()
const notifications = useNotificationStore()
const toast = useToastStore()

/*
  관계 코드(서버) → 화면 이름. 프로필 화면과 같은 표기를 쓴다.
  overall(종합)은 "관계 채움" 개수에서 빼야 하므로 따로 표시해 둔다.
*/
const RELATION_VIEW = {
  overall: { key: 'all', name: '종합', overall: true },
  friend: { key: 'friend', name: '친구' },
  romantic: { key: 'lover', name: '연인' },
  family: { key: 'family', name: '가족' },
  colleague: { key: 'coworker', name: '동료' },
  other: { key: 'etc', name: '기타' },
}

// ── 내 정보 ─────────────────────────────────
// 이름을 크게, 그 아래 @닉네임 — 프로필 화면(ProfileIdentityCard)과 같은 표기
const me = ref({ name: '', nickname: '', userImageUrl: '' })
const displayName = computed(() => me.value.name || me.value.nickname || '나')

// ── 프로필 완성도 · 오늘의 발견 ──────────────
const profileLoading = ref(true)
// [{ key, name, filled }] — 종합은 빼고 실제 관계만
const relationStates = ref([])
// 오늘의 발견 후보 (종합과 차이가 큰 것부터)
const insights = ref([])

// 인사 줄 오른쪽 미니 게이지 (완성도 카드의 요약판)
const filledCount = computed(() => relationStates.value.filter((item) => item.filled).length)
const miniFillPct = computed(() => {
  const total = relationStates.value.length
  return total ? `${(filledCount.value / total) * 100}%` : '0%'
})

async function loadProfileData(relations) {
  const views = relations
    .map((item) => ({
      ...RELATION_VIEW[item.relationType],
      relationId: item.relationId,
      relationType: item.relationType,
    }))
    .filter((item) => item.key)

  const real = views.filter((item) => !item.overall)

  // 관계마다 프로필이 있는지(404 면 없음) 확인 — 완성도 계산에 쓴다
  const filledList = await Promise.all(
    real.map(async (item) => {
      try {
        return { ...item, filled: Boolean(await fetchRelationProfile(item.relationId)) }
      } catch {
        return { ...item, filled: false }
      }
    }),
  )
  // relationType 은 업로드 구역에서 그 관계를 미리 골라주는 데 쓴다
  relationStates.value = filledList.map(({ key, name, filled, relationType }) => ({
    key,
    name,
    filled,
    relationType,
  }))

  /*
    채워진 관계의 비교 데이터를 모아 "오늘의 발견" 후보를 만든다.
    한 관계에서 차이가 가장 큰 지표 하나만 뽑아 관계마다 한 개씩 쌓는다.
  */
  const filled = filledList.filter((item) => item.filled)
  const comparisons = await Promise.all(
    filled.map(async (item) => {
      try {
        const data = await fetchRelationComparison(item.relationId)
        const metrics = data?.metrics ?? []
        if (!metrics.length) return null
        const top = [...metrics].sort(
          (a, b) => Math.abs(b.difference ?? 0) - Math.abs(a.difference ?? 0),
        )[0]
        if (!top || Math.abs(top.difference ?? 0) === 0) return null
        return {
          relationKey: item.key,
          relationName: item.name,
          label: top.label,
          overallScore: top.overallScore,
          relationScore: top.relationScore,
          difference: top.difference,
        }
      } catch {
        return null
      }
    }),
  )
  insights.value = comparisons
    .filter(Boolean)
    .sort((a, b) => Math.abs(b.difference) - Math.abs(a.difference))

  profileLoading.value = false
}

// ── 오늘의 질문 (내 AI 와 대화 시작) ─────────
const QUESTION_POOL = [
  '내가 화났을 때 제일 먼저 하는 말은 뭐야?',
  '나는 어떤 사람에게 제일 다정해져?',
  '내 말버릇 중에 고치면 좋은 건 뭐야?',
  '친구와 있을 때 나는 어떤 역할을 할까?',
  '최근 내 말투가 달라졌을까?',
  '나는 왜 이 사람에게만 설명이 길어질까?',
]

// 날짜를 씨앗으로 3개를 고른다 (같은 날엔 같은 질문, 내일이면 바뀐다)
const questions = computed(() => {
  const now = new Date()
  const dayNumber = Math.floor(
    new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime() / 86400000,
  )
  return [0, 1, 2].map((offset) => ({
    no: offset + 1,
    text: QUESTION_POOL[(dayNumber + offset) % QUESTION_POOL.length],
  }))
})

// 질문을 누르면 내 AI 채팅으로 가서 바로 물어본다
function askQuestion(text) {
  router.push({ path: '/chat', query: { q: text } })
}

// ── 내 AI 에게 도착한 새 채팅 ────────────────
const receivedChats = ref([])

async function loadChats() {
  try {
    const { items } = await personaApi.getChats('receive', undefined, 5)
    receivedChats.value = (items ?? []).map((item) => ({
      id: item.personaChatId,
      name: item.partner?.nickname || '익명',
      imageUrl: item.partner?.userImageUrl || '',
      relationName: item.relationName,
      time: formatRelative(new Date(item.createdAt)),
    }))
  } catch {
    receivedChats.value = []
  }
}

function formatRelative(date) {
  if (Number.isNaN(date.getTime())) return ''
  const minutes = Math.floor((Date.now() - date.getTime()) / 60000)
  if (minutes < 1) return '방금'
  if (minutes < 60) return `${minutes}분 전`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}시간 전`
  const days = Math.floor(hours / 24)
  if (days === 1) return '어제'
  if (days < 7) return `${days}일 전`
  return `${date.getMonth() + 1}월 ${date.getDate()}일`
}

/*
  ── 아래 셋은 아직 백엔드 API 가 없어 더미다 ──
  API 가 생기면 이 배열만 응답으로 바꾸면 화면은 그대로 동작한다.
    · 답해야 할 공개 요청 (지금은 /share-requests 도 더미를 쓴다)
    · 친구의 공유 대화
    · 친구 프로필 갱신
*/
const pendingRequests = ref([
  { id: 1, name: '민준', text: '내 AI와 나눈 대화를 공개해달라고 했어요' },
  { id: 2, name: '하늘', text: '내 AI와 나눈 대화를 공개해달라고 했어요' },
])

// friendId = 누르면 갈 친구의 사용자 id (그 사람의 공개 프로필로 간다)
const sharedConvos = ref([
  {
    id: 1,
    friendId: 101,
    initial: '민',
    tone: 'violet',
    title: 'MBTI 논쟁 풀버전',
    who: '민준 님의 AI와의 대화',
    time: '1시간 전',
    likes: 47,
    recency: 2,
  },
  {
    id: 2,
    friendId: 102,
    initial: '하',
    tone: 'mint',
    title: '고민 상담 받아본 대화',
    who: '하늘 님 공개',
    time: '어제',
    likes: 132,
    recency: 3,
  },
  {
    id: 3,
    friendId: 103,
    initial: '도',
    tone: 'coral',
    title: '팀장님 말투 분석해봄',
    who: '도윤 님의 AI와의 대화',
    time: '30분 전',
    likes: 12,
    recency: 1,
  },
])

const sharedSort = ref('popular') // 'popular' | 'recent'
const shownConvos = computed(() =>
  [...sharedConvos.value].sort((a, b) =>
    sharedSort.value === 'popular' ? b.likes - a.likes : a.recency - b.recency,
  ),
)

const friendUpdates = ref([
  {
    id: 1,
    friendId: 104,
    initial: '서',
    tone: 'violet',
    text: '서연 님의 말투 스펙트럼이 갱신됐어요',
    time: '3시간 전',
  },
  {
    id: 2,
    friendId: 103,
    initial: '도',
    tone: 'coral',
    text: '도윤 님이 새 관계(동료)를 채웠어요',
    time: '어제',
  },
  {
    id: 3,
    friendId: 101,
    initial: '민',
    tone: 'violet',
    text: '민준 님의 AI가 더 정확해졌어요',
    time: '어제',
  },
  {
    id: 4,
    friendId: 102,
    initial: '하',
    tone: 'mint',
    text: '하늘 님이 연인 관계 프로필을 공개했어요',
    time: '2일 전',
  },
])

/*
  ── 대화 올리기 ──────────────────────────────
  시안대로 업로드는 따로 접힌 구역을 두지 않고, "대화 올리기" 를 누르면
  본문 흐름 안에 펼쳐진다. (분석 현황 카드와 완성도 카드가 이 버튼을 갖는다)
  특정 관계를 채우러 온 것이면(예: 연인 대화 올리기) 그 관계가 골라진 채로 열린다.
*/
const uploadOpen = ref(false)
const uploadPreset = ref('')

async function goUpload(relationType = '') {
  uploadPreset.value = relationType || ''
  uploadOpen.value = true
  // 펼쳐진 뒤에 내려가야 목표 위치가 제대로 잡힌다
  await nextTick()
  scrollToId('analyze')
}

async function startAnalysis(payload) {
  if (!payload?.files?.length) {
    toast.show('분석할 대화 파일을 먼저 올려주세요.')
    return
  }
  if (!payload.relationId) {
    toast.show('상대와의 관계를 선택해 주세요.')
    return
  }

  let jobId
  try {
    // 대화 원문은 브라우저에서 암호화한 뒤 보낸다. 평문은 서버로 나가지 않는다.
    const text = await readChatFiles(payload.files)
    jobId = await requestAnalysis({ text, relationId: payload.relationId })
  } catch (error) {
    toast.show(`분석 요청에 실패했어요. ${error.message}`)
    return
  }

  notifications.startAnalysis(jobId)
  toast.show('대화 분석이 진행중이에요. 끝나면 알림으로 알려드려요.', { spinner: true })

  // 맨 위 분석 카드에서 진행률을 볼 수 있게 올려보낸다
  const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  window.scrollTo({ top: 0, behavior: reduceMotion ? 'auto' : 'smooth' })
}

onMounted(async () => {
  notifications.fetch()
  loadChats()

  getMyInfo()
    .then((info) => {
      if (info) me.value = info
    })
    .catch(() => {})

  // 완성도와 오늘의 발견이 같은 관계 목록을 쓰므로 한 번만 받아 넘긴다
  let relations
  try {
    relations = (await fetchRelations()) ?? []
  } catch {
    profileLoading.value = false
    return
  }
  loadProfileData(relations)
})
</script>

<template>
  <div class="page">
    <div class="column">
      <!-- ── 인사 (이름 + @닉네임 + 완성도 미니 게이지) ── -->
      <header class="greet">
        <ProfileAvatar :size="56" :src="me.userImageUrl" ring />
        <div class="greet-text">
          <h1 class="hello">{{ displayName }} 님, 안녕하세요</h1>
          <p v-if="me.nickname" class="handle">@{{ me.nickname }}</p>
        </div>

        <!-- 완성도 요약 — 오른쪽 끝에서 프로필로 데려간다 -->
        <RouterLink v-if="!profileLoading && relationStates.length" to="/profile" class="mini">
          <span class="mini-track">
            <span class="mini-fill" :style="{ width: miniFillPct }" />
          </span>
          <span class="mini-label">관계 {{ filledCount }}/{{ relationStates.length }} 채움 ›</span>
        </RouterLink>
      </header>

      <!-- ── 2단 배치: 본문 + 오른쪽 레일 ────────── -->
      <div class="home-grid">
        <!-- ══ 왼쪽 본문 ══ -->
        <div class="main-col">
          <!-- 좁은 화면에서는 급한 것(공개 요청)을 맨 위로 올린다 -->
          <HomeCard
            v-if="pendingRequests.length"
            class="requests-mobile"
            title="답해야 할 공개 요청"
            tone="coral"
            :action-label="`${pendingRequests.length}건 모두 보기`"
            action-to="/share-requests"
            rail
          >
            <ul class="req-list">
              <li v-for="req in pendingRequests" :key="req.id" class="req">
                <span class="req-text">
                  <strong>{{ req.name }}</strong> 님이 {{ req.text }}
                </span>
                <RouterLink to="/share-requests" class="req-btn">보기</RouterLink>
              </li>
            </ul>
          </HomeCard>

          <!-- 1. 분석 현황 (버튼을 누르면 맨 아래 업로드 구역이 열린다) -->
          <AnalysisStatusCard @upload="goUpload()" />

          <!-- 2. 오늘의 발견 -->
          <TodayInsightCard :candidates="insights" :loading="profileLoading" />

          <!-- 3. 오늘의 질문 -->
          <HomeCard
            title="오늘의 질문"
            desc="누르면 바로 대화가 시작돼요"
            action-label="내 AI로 가기"
            action-to="/chat"
          >
            <div class="q-grid">
              <button
                v-for="q in questions"
                :key="q.no"
                type="button"
                class="q"
                @click="askQuestion(q.text)"
              >
                <span class="q-no">Q{{ q.no }}</span>
                <span class="q-text">{{ q.text }}</span>
              </button>
            </div>
          </HomeCard>

          <!-- 4. 친구의 공유 대화 -->
          <HomeCard title="친구의 공유 대화">
            <!-- 인기 / 최신 — 제목 오른쪽 -->
            <template #action>
              <div class="seg" role="tablist" aria-label="정렬 기준">
                <button
                  type="button"
                  role="tab"
                  class="seg-tab"
                  :class="{ on: sharedSort === 'popular' }"
                  :aria-selected="sharedSort === 'popular'"
                  @click="sharedSort = 'popular'"
                >
                  인기
                </button>
                <button
                  type="button"
                  role="tab"
                  class="seg-tab"
                  :class="{ on: sharedSort === 'recent' }"
                  :aria-selected="sharedSort === 'recent'"
                  @click="sharedSort = 'recent'"
                >
                  최신
                </button>
              </div>
            </template>

            <ul class="convo-list">
              <li v-for="item in shownConvos" :key="item.id">
                <!-- 줄 전체가 그 공개 대화로 가는 링크다 -->
                <RouterLink :to="`/friends/${item.friendId}?convo=${item.id}`" class="convo">
                  <span class="convo-avatar" :class="item.tone">{{ item.initial }}</span>
                  <span class="convo-body">
                    <span class="convo-title">{{ item.title }}</span>
                    <span class="convo-meta">{{ item.who }} · {{ item.time }}</span>
                  </span>
                  <!-- 공개 대화 목록(PublicConvoList)과 같은 표기 -->
                  <span class="convo-likes">👍 {{ item.likes }}</span>
                </RouterLink>
              </li>
            </ul>
          </HomeCard>
        </div>

        <!-- ══ 오른쪽 레일 ══ -->
        <aside class="side-rail">
          <!-- 1. 답해야 할 공개 요청 (액션 필요 항목 최우선) -->
          <HomeCard
            v-if="pendingRequests.length"
            class="requests-rail"
            title="답해야 할 공개 요청"
            tone="coral"
            :action-label="`${pendingRequests.length}건 모두 보기`"
            action-to="/share-requests"
            rail
          >
            <ul class="req-list">
              <li v-for="req in pendingRequests" :key="req.id" class="req">
                <span class="req-text">
                  <strong>{{ req.name }}</strong> 님이 {{ req.text }}
                </span>
                <RouterLink to="/share-requests" class="req-btn">보기</RouterLink>
              </li>
            </ul>
          </HomeCard>

          <!-- 2. 내 프로필 완성도 -->
          <ProfileProgressCard
            :relations="relationStates"
            :loading="profileLoading"
            @upload="goUpload"
          />

          <!-- 3. 내 AI 에게 도착한 채팅 -->
          <HomeCard
            title="도착한 채팅"
            action-label="전체 보기"
            action-to="/messages"
            rail
          >
            <ul v-if="receivedChats.length" class="chat-list">
              <li v-for="chat in receivedChats" :key="chat.id">
                <!-- 누르면 그 대화가 열린 메시지함으로 간다 -->
                <RouterLink :to="`/messages?chat=${chat.id}`" class="chat">
                  <ProfileAvatar :size="34" :src="chat.imageUrl" />
                  <span class="chat-body">
                    <span class="chat-name">{{ chat.name }} 님</span>
                    <span class="chat-desc">
                      {{ chat.relationName ? `${chat.relationName} 관계로 대화했어요` : '내 AI와 대화했어요' }}
                    </span>
                  </span>
                  <span class="chat-time">{{ chat.time }}</span>
                </RouterLink>
              </li>
            </ul>
            <p v-else class="empty">
              아직 내 AI와 대화한 사람이 없어요. 프로필을 공개하면 친구들이 찾아와요.
            </p>
          </HomeCard>

          <!-- 4. 친구 프로필 갱신 -->
          <HomeCard title="친구 프로필 갱신" rail>
            <ul class="update-list">
              <li v-for="u in friendUpdates" :key="u.id">
                <!-- 누르면 그 친구의 공개 프로필로 간다 -->
                <RouterLink :to="`/friends/${u.friendId}`" class="update">
                  <span class="update-avatar" :class="u.tone">{{ u.initial }}</span>
                  <span class="update-body">
                    <span class="update-text">{{ u.text }}</span>
                    <span class="update-time">{{ u.time }}</span>
                  </span>
                </RouterLink>
              </li>
            </ul>
          </HomeCard>
        </aside>
      </div>

      <!--
        ── 대화 올리기 (맨 아래, 평소에는 접혀 있다) ──
        홈에 들어올 때마다 큰 업로드 폼이 먼저 보일 필요는 없다.
        위 카드들의 "대화 올리기" 를 누르면 펼쳐지며 이 자리로 내려온다.
      -->
      <section id="analyze" class="analyze">
        <button
          type="button"
          class="analyze-toggle"
          :aria-expanded="uploadOpen"
          aria-controls="analyze-body"
          @click="uploadOpen = !uploadOpen"
        >
          <span class="toggle-text">
            <span class="toggle-title">대화 올리고 프로필 갱신하기</span>
            <span class="toggle-desc">
              올린 대화는 프로필을 만드는 데만 쓰이고, 원본은 저장하지 않아요
            </span>
          </span>
          <svg
            class="chev"
            :class="{ up: uploadOpen }"
            width="18"
            height="18"
            viewBox="0 0 18 18"
            fill="none"
            aria-hidden="true"
          >
            <path d="M4.5 6.75 L9 11.25 L13.5 6.75" stroke="currentColor" stroke-width="1.6" />
          </svg>
        </button>

        <div v-if="uploadOpen" id="analyze-body" class="analyze-card">
          <ChatUploadSection
            always-enabled
            :preset-relation-type="uploadPreset"
            @start="startAnalysis"
          />
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

/* 시안: 1100px 중앙 컬럼 · padding 28/24/56 */
.column {
  display: flex;
  flex-direction: column;
  gap: 18px;
  width: 1100px;
  max-width: 100%;
  padding: 28px 24px 56px;
  box-sizing: border-box;
}

/* ── 인사 (이름 + @닉네임 + 오른쪽 미니 게이지) ── */
.greet {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 6px 2px 2px;
}
.greet-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.hello {
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--dm-violet-15);
}
.handle {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 완성도 미니 게이지 — 시안 110×6 + 라벨 13px */
.mini {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-left: auto;
  flex-shrink: 0;
}
.mini-track {
  display: block;
  width: 110px;
  height: 6px;
  border-radius: 999px;
  background: rgba(184, 166, 232, 0.25);
  overflow: hidden;
}
.mini-fill {
  display: block;
  height: 6px;
  border-radius: 999px;
  background: linear-gradient(to right, #b8a6e8, var(--dm-brand-purple));
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
.mini-label {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}
.mini:hover .mini-label {
  color: var(--dm-brand-purple);
}

/* ── 2단 배치 (시안: 1fr 340px) ────────────── */
/*
  두 열을 같은 높이로 늘린다(stretch). 그래야 각 열 마지막 카드
  (친구의 공유 대화 · 친구 프로필 갱신)의 바닥이 서로 맞는다.
*/
.home-grid {
  display: grid;
  grid-template-columns: 1fr 340px;
  gap: 16px;
  align-items: stretch;
}
.main-col,
.side-rail {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
/*
  각 열의 마지막 카드가 남은 자리를 채운다 → 두 카드의 아래 끝이 같아진다.
  넘치는 목록은 카드 안에서 스크롤된다 (min-height:0 이 있어야 줄어들 수 있다)
*/
.main-col > :last-child,
.side-rail > :last-child {
  flex: 1;
  min-height: 0;
}

/*
  공개 요청은 레일 맨 위에 두되, 좁은 화면에서는 본문 맨 위로 올린다.
  같은 카드를 두 자리에 두고 화면 폭에 따라 하나만 보여준다.
*/
.requests-mobile {
  display: none;
}

/* ── 대화 올리기 (맨 아래 접었다 펴는 구역) ── */
.analyze {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  margin-top: 2px;
  scroll-margin-top: 20px;
}

/* 접혀 있을 때 보이는 줄 — 홈 카드와 같은 규칙 */
.analyze-toggle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  width: 100%;
  padding: 18px 26px;
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 20px;
  backdrop-filter: blur(14px);
  font-family: inherit;
  text-align: left;
  color: var(--dm-text-heading);
  cursor: pointer;
  transition:
    background 0.2s,
    border-color 0.2s;
}
.analyze-toggle:hover {
  background: var(--dm-white-75);
  border-color: var(--dm-border-violet-45);
}
.toggle-text {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.toggle-title {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.01em;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-18);
}
.toggle-desc {
  font-size: 12.5px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  word-break: keep-all;
}
.chev {
  flex-shrink: 0;
  color: var(--dm-brand-purple);
  transition: transform 0.25s ease;
}
.chev.up {
  transform: rotate(180deg);
}

/* 펼쳐진 업로드 폼 */
.analyze-card {
  display: flex;
  justify-content: center;
  width: 100%;
  max-width: 664px;
  padding: 26px;
  box-sizing: border-box;
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 20px;
  backdrop-filter: blur(14px);
}

/* ── 공개 요청 ────────────────────────────── */
.req-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  list-style: none;
}
.req {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-top: 1px solid var(--dm-divider-violet-16, var(--dm-border-violet-30));
}
.req:first-child {
  border-top: none;
  padding-top: 0;
}
.req-text {
  flex: 1;
  min-width: 0;
  font-size: 13.5px;
  line-height: 1.5;
  color: var(--dm-text-heading);
  word-break: keep-all;
}
.req-text strong {
  font-weight: 700;
}
/* 인트로의 빈 버튼 규칙 (흰 배경 + 보라 보더 → 호버 시 보라 글자) */
.req-btn {
  flex-shrink: 0;
  padding: 6px 14px;
  border-radius: var(--dm-radius-pill);
  border: 1px solid var(--dm-border-violet-45);
  background: var(--dm-surface-white-60);
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
  transition:
    background 0.2s,
    color 0.2s;
}
.req-btn:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}

/* ── 오늘의 질문 ──────────────────────────── */
.q-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}
.q {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 18px;
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 16px;
  background: var(--dm-surface-white-60);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    background 0.2s,
    border-color 0.2s,
    transform 0.25s cubic-bezier(0.22, 1, 0.36, 1);
}
.q:hover {
  background: var(--dm-white-90);
  border-color: var(--dm-blue-63-30);
  transform: translateY(-3px);
}
.q-no {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
}
.q-text {
  font-size: 14px;
  font-weight: 500;
  line-height: 1.55;
  color: var(--dm-text-heading);
  word-break: keep-all;
}

/* ── 새 채팅 ──────────────────────────────── */
.chat-list {
  display: flex;
  flex-direction: column;
  list-style: none;
}
/* 줄 전체가 링크 — 옆으로 조금 넓혀 누를 자리를 넉넉히 둔다 */
.chat {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 8px;
  border-radius: 12px;
  transition: background 0.15s;
}
.chat-list li + li .chat {
  box-shadow: inset 0 1px 0 var(--dm-divider-violet-16, var(--dm-border-violet-30));
}
.chat:hover {
  background: var(--dm-surface-white-60);
  box-shadow: none;
}
.chat-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.chat-name {
  font-size: 13.5px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.chat-desc {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.chat-time {
  flex-shrink: 0;
  font-size: 11.5px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
}
/* 목록이 짧아도 카드 높이가 옆과 맞도록 위로 붙인다 */
.chat-list {
  margin-bottom: auto;
}

/* ── 친구의 공유 대화 ─────────────────────── */
.seg {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-violet-12);
  align-self: flex-start;
}
.seg-tab {
  padding: 6px 16px;
  border: none;
  border-radius: var(--dm-radius-pill);
  background: transparent;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s;
}
.seg-tab.on {
  background: #fff;
  color: var(--dm-brand-purple);
  box-shadow: 0 2px 8px rgba(107, 77, 166, 0.15);
}

/*
  목록이 길어져도 카드가 끝없이 늘어나지 않게 상한을 둔다.
  넘치면 카드 안에서만 스크롤된다 (페이지가 길어지지 않는다).
  스크롤바가 글자에 붙지 않게 오른쪽을 띄우고 그만큼 음수 마진으로 되돌린다.
*/
.convo-list {
  flex: 1;
  min-height: 0;
  max-height: 280px;
  display: flex;
  flex-direction: column;
  list-style: none;
  overflow-y: auto;
  overflow-x: hidden;
  padding-right: 4px;
}
/* 줄 전체가 그 공개 대화로 가는 링크 */
.convo {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 8px;
  border-radius: 12px;
  transition: background 0.15s;
}
.convo-list li + li .convo {
  box-shadow: inset 0 1px 0 var(--dm-divider-violet-16, var(--dm-border-violet-30));
}
.convo:hover {
  background: var(--dm-surface-white-60);
  box-shadow: none;
}
.convo-avatar {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 700;
}
.convo-avatar.violet {
  background: rgba(184, 166, 232, 0.3);
  color: var(--dm-brand-purple);
}
.convo-avatar.mint {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.convo-avatar.coral {
  background: var(--dm-red-82-25);
  color: var(--dm-red-62);
}
.convo-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.convo-title {
  font-size: 13.5px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.convo-meta {
  font-size: 11.5px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.convo-likes {
  flex-shrink: 0;
  font-size: 11.5px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── 친구 프로필 갱신 ─────────────────────── */
/* 공유 대화 목록과 같은 규칙 — 카드 안에서만 스크롤된다 */
.update-list {
  flex: 1;
  min-height: 0;
  max-height: 280px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  list-style: none;
  overflow-y: auto;
  overflow-x: hidden;
  padding-right: 4px;
}
/* 줄 전체가 그 친구의 공개 프로필로 가는 링크 (공유 대화와 같은 규칙) */
.update {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 8px;
  border-radius: 12px;
  transition: background 0.15s;
}
.update-list li + li .update {
  box-shadow: inset 0 1px 0 var(--dm-divider-violet-16, var(--dm-border-violet-30));
}
.update:hover {
  background: var(--dm-surface-white-60);
  box-shadow: none;
}
/* 공유 대화의 아바타와 같은 크기·색 규칙 (두 카드가 나란히 있어 통일감이 필요하다) */
.update-avatar {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 700;
}
.update-avatar.violet {
  background: rgba(184, 166, 232, 0.3);
  color: var(--dm-brand-purple);
}
.update-avatar.mint {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.update-avatar.coral {
  background: var(--dm-red-82-25);
  color: var(--dm-red-62);
}
.update-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.update-text {
  font-size: 12.5px;
  font-weight: 500;
  line-height: 1.45;
  color: var(--dm-text-heading);
  word-break: keep-all;
}
.update-time {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.empty {
  font-size: 13px;
  line-height: 1.6;
  color: var(--dm-text-muted);
  word-break: keep-all;
}

/* ── 좁은 화면 ────────────────────────────── */
/* 시안: 960px 이하에서 레일을 본문 아래로 내리고, 공개 요청만 맨 위로 */
@media (max-width: 960px) {
  .home-grid {
    grid-template-columns: 1fr;
  }
  .requests-mobile {
    display: flex;
  }
  .requests-rail {
    display: none;
  }
}
@media (max-width: 640px) {
  .column {
    padding: 20px 16px 48px;
  }
  .greet {
    flex-wrap: wrap;
  }
  .mini {
    margin-left: 0;
    width: 100%;
  }
  .q-grid {
    grid-template-columns: 1fr;
  }
  .analyze-toggle {
    padding: 16px 18px;
  }
  .analyze-card {
    padding: 20px 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .q:hover {
    transform: none;
  }
  .mini-fill {
    transition: none;
  }
}
</style>
