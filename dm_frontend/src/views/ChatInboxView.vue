<!--
  ChatInboxView = 메시지함 페이지 ('/messages')
  Figma: 240:838 "7-1. 메시지함 (받은 대화 · 통합 화면)"

  - 받은 대화: 다른 사람이 내 AI 와 나눈 대화 — 보기 전용 (하단 입력 비활성)
  - 보낸 대화: 내가 다른 사람의 AI 와 나눈 대화 — 메시지 전송 가능
  나 자신과 대화 화면(ChatSelfView)과 같은 요소를 재사용한다:
  카톡식 메타(프사·이름·시간), 입력중 표시(점 3개 + 둠칫 프사), 자동 스크롤.

  대화 데이터는 아직 백엔드가 없어서 더미다.
-->
<script setup>
import { ref, computed, watch, nextTick, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import InboxSidebar from '@/components/chat/InboxSidebar.vue'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'

const route = useRoute()
const router = useRouter()

// ── 더미 데이터 (API 연결 시 교체)
// 받은 대화: from 'them' = 상대방(사람), 'mine' = 내 AI 의 답변
const receivedChats = ref([
  {
    id: 1,
    name: '익명',
    unread: 2,
    lastAt: '1시간 전',
    messages: [
      {
        id: 11,
        from: 'them',
        text: '안녕! 너에 대해 궁금해서 왔어.',
        time: '오후 8:02',
        date: '7월 28일 (화)',
      },
      {
        id: 12,
        from: 'mine',
        text: '어서 와! 뭐든 물어봐 ㅎㅎ',
        time: '오후 8:02',
        date: '7월 28일 (화)',
      },
    ],
  },
  {
    id: 2,
    name: '김민서',
    unread: 3,
    lastAt: '15시간 전',
    // Figma 240:952 의 대화 그대로 (이틀에 걸친 대화 — 날짜 구분선 확인용)
    messages: [
      {
        id: 21,
        from: 'them',
        text: '안녕하세요! 저는 민서에요. 당신에 대해 궁금한 게 있어서 왔어요.',
        time: '오후 7:12',
        date: '7월 27일 (월)',
      },
      {
        id: 22,
        from: 'mine',
        text: '안녕 민서! 반가워. 뭐가 궁금해?',
        time: '오후 7:12',
        date: '7월 27일 (월)',
      },
      {
        id: 23,
        from: 'them',
        text: '친구들 사이에서는 어떤 편이야? 되게 활발할 것 같아.',
        time: '오후 7:13',
        date: '7월 27일 (월)',
      },
      {
        id: 24,
        from: 'mine',
        text: '뭐 오글거리게 그런걸 물어보고 그래? 친구들이 맨날 나를 갈궈서 힘들어..',
        time: '오후 6:40',
        date: '7월 28일 (화)',
      },
      {
        id: 25,
        from: 'them',
        text: '오 ㅋㅋ. 1대1로 얘기할 때는 어때?',
        time: '오후 6:41',
        date: '7월 28일 (화)',
      },
      {
        id: 26,
        from: 'mine',
        text: '1대1일때는 좀 덜 놀리는거 같아.',
        time: '오후 6:41',
        date: '7월 28일 (화)',
      },
    ],
  },
  {
    id: 3,
    name: '홍서준',
    unread: 0,
    lastAt: '12시간 전',
    messages: [
      {
        id: 31,
        from: 'them',
        text: '요즘 뭐하고 지내?',
        time: '오전 10:20',
        date: '7월 28일 (화)',
      },
      {
        id: 32,
        from: 'mine',
        text: '요즘 프로젝트 하느라 바빠 ㅋㅋ 너는?',
        time: '오전 10:21',
        date: '7월 28일 (화)',
      },
    ],
  },
])

// 보낸 대화: from 'them' = 상대방의 AI, 'mine' = 나
const sentChats = ref([
  {
    id: 101,
    name: '박지훈',
    unread: 0,
    lastAt: '2시간 전',
    messages: [
      {
        id: 111,
        from: 'mine',
        text: '지훈아 안녕! 너 요즘 운동 열심히 한다며?',
        time: '오후 1:40',
        date: '7월 29일 (수)',
      },
      {
        id: 112,
        from: 'them',
        text: '어 맞아 ㅋㅋ 요즘 헬스에 푹 빠졌어. 같이 갈래?',
        time: '오후 1:41',
        date: '7월 29일 (수)',
      },
    ],
  },
  {
    id: 102,
    name: '이수아',
    // 내가 익명으로 진행한 대화 — 공개 요청 시 익명으로만 공개할 수 있다
    anonymous: true,
    unread: 0,
    lastAt: '어제',
    messages: [
      {
        id: 121,
        from: 'mine',
        text: '수아야, 너는 스트레스 받으면 어떻게 풀어?',
        time: '오후 5:03',
        date: '7월 28일 (화)',
      },
      {
        id: 122,
        from: 'them',
        text: '나는 무조건 맛있는 거 먹기! 너도 같이 먹으러 가자 ㅎㅎ',
        time: '오후 5:04',
        date: '7월 28일 (화)',
      },
    ],
  },
])

// ── 화면 상태
const activeTab = ref('received') // 'received' | 'sent'
const selectedId = ref(2) // 디자인 기본값: 김민서 대화가 열려 있음
const draft = ref('')
let nextId = 1000

// 친구 프로필의 "대화 시작하기"로 들어온 경우 (?tab=sent&friend=이름)
// 그 친구와의 대화를 열고, 없으면 빈 대화를 새로 만든다
if (route.query.tab === 'sent') activeTab.value = 'sent'
if (route.query.friend) {
  const name = String(route.query.friend)
  activeTab.value = 'sent'
  let chat = sentChats.value.find((c) => c.name === name)
  if (!chat) {
    chat = { id: nextId++, name, unread: 0, lastAt: '방금', messages: [] }
    sentChats.value.unshift(chat)
  }
  selectedId.value = chat.id
}

const chats = computed(() =>
  activeTab.value === 'received' ? receivedChats.value : sentChats.value,
)
const current = computed(() => chats.value.find((c) => c.id === selectedId.value) ?? null)
const isReadOnly = computed(() => activeTab.value === 'received')

// 왼쪽(상대) 말풍선에 붙는 이름: 받은 대화 = 사람, 보낸 대화 = 그 사람의 AI
const themName = computed(() =>
  current.value ? (isReadOnly.value ? current.value.name : `${current.value.name}의 AI`) : '',
)

// 상대 AI 입력중 표시 (보낸 대화 탭 전용)
const aiTyping = ref(false)
let replyTimer = null

function cancelPendingReply() {
  clearTimeout(replyTimer)
  replyTimer = null
  aiTyping.value = false
}
onUnmounted(cancelPendingReply)

// 자동 스크롤
const chatWrapEl = ref(null)
watch([() => current.value?.messages.length, aiTyping], async () => {
  await nextTick()
  chatWrapEl.value?.scrollTo({ top: chatWrapEl.value.scrollHeight, behavior: 'smooth' })
})

function changeTab(tab) {
  cancelPendingReply()
  activeTab.value = tab
  // 탭의 첫 대화를 자동으로 연다
  selectedId.value = chats.value[0]?.id ?? null
}

function openChat(chat) {
  cancelPendingReply()
  selectedId.value = chat.id
  chat.unread = 0 // 읽음 처리
}

function formatTime(date = new Date()) {
  const h = date.getHours()
  const m = String(date.getMinutes()).padStart(2, '0')
  return `${h < 12 ? '오전' : '오후'} ${h % 12 || 12}:${m}`
}

// '7월 29일 (수)' — 인스타식 날짜 구분선용
function formatDate(date = new Date()) {
  const day = ['일', '월', '화', '수', '목', '금', '토'][date.getDay()]
  return `${date.getMonth() + 1}월 ${date.getDate()}일 (${day})`
}

function send() {
  const text = draft.value.trim()
  if (!text || isReadOnly.value || !current.value) return
  current.value.messages.push({
    id: nextId++,
    from: 'mine',
    text,
    time: formatTime(),
    date: formatDate(),
  })
  draft.value = ''

  // 상대 AI 답변 준비중 → 임시 응답
  // TODO: 백엔드 상대 AI 응답 API 연결 (api/chat.js)
  cancelPendingReply()
  aiTyping.value = true
  replyTimer = setTimeout(() => {
    current.value?.messages.push({
      id: nextId++,
      from: 'them',
      text: '아직 연결 준비 중이야! 곧 진짜 답변으로 대답해줄게 ㅎㅎ',
      time: formatTime(),
      date: formatDate(),
    })
    aiTyping.value = false
  }, 2200)
}

// 사이드바 "공개 요청" → 공개 요청 목록 페이지로
function goShareRequests() {
  router.push('/share-requests')
}

// 상세 헤더 "공개 요청하기" — 이 대화의 재밌는 구간을 골라 공개 요청을 보낸다
function requestShare() {
  if (!current.value) return
  router.push({
    path: '/share-request',
    query: {
      friend: current.value.name,
      // 익명으로 진행한 대화면 공개 요청 화면에서 실명 공개를 잠근다
      ...(current.value.anonymous ? { anonymous: '1' } : {}),
    },
  })
}

// ⋯ 메뉴 동작
function blockChat() {
  // TODO: 차단 API 연결
}
function reportChat() {
  // TODO: 신고 API 연결
}
function leaveChat(chat) {
  // 목록에서 제거하고, 열려 있던 대화면 다른 대화로 넘어간다
  const list = activeTab.value === 'received' ? receivedChats : sentChats
  list.value = list.value.filter((c) => c.id !== chat.id)
  if (selectedId.value === chat.id) selectedId.value = chats.value[0]?.id ?? null
  // TODO: 대화 나가기 API 연결
}
</script>

<template>
  <!-- AppHeader(100px)를 뺀 화면 전체. 스크롤은 채팅 영역 안에서만 -->
  <div class="inbox-page">
    <InboxSidebar
      :active-tab="activeTab"
      :chats="chats"
      :selected-id="selectedId"
      @change-tab="changeTab"
      @select="openChat"
      @share="goShareRequests"
      @block="blockChat"
      @report="reportChat"
      @leave="leaveChat"
    />

    <!-- 상세 패널 (240:938) -->
    <div v-if="current" class="detail">
      <!-- PHead (240:939) -->
      <div class="p-head">
        <ProfileAvatar :size="44" :initial="current.name[0]" />
        <div class="p-title">
          <p class="p-name">{{ current.name }}</p>
          <p class="p-sub">
            {{ isReadOnly ? '내 디지털 AI와의 대화' : `${current.name}님의 AI와의 대화` }}
          </p>
        </div>
        <!-- 받은/보낸 대화 어느 쪽이든 재밌는 구간을 공개 요청할 수 있다 -->
        <button type="button" class="cta" @click="requestShare">공개 요청하기</button>
      </div>

      <!-- 대화 영역 -->
      <div ref="chatWrapEl" class="chat-wrap">
        <div class="chat-col">
          <!-- 안내 배너 (240:953) -->
          <div class="banner">
            <template v-if="isReadOnly">
              {{ current.name }}님이 당신의 디지털 AI와 나눈 대화예요. 실제 답장은 아니에요.
            </template>
            <template v-else>
              {{ current.name }}님의 디지털 AI와 나눈 대화예요. {{ current.name }}님의 실제 답장은
              아니에요.
            </template>
          </div>

          <template v-for="(m, i) in current.messages" :key="m.id">
            <!-- 날짜가 바뀌면 인스타처럼 가운데에 날짜 표시 -->
            <p v-if="m.date && m.date !== current.messages[i - 1]?.date" class="date-divider">
              {{ m.date }}
            </p>

            <!-- 상대: 프사 + 이름 + 말풍선 + 시간 (카톡식) -->
            <div v-if="m.from === 'them'" class="msg-row them">
              <ProfileAvatar :size="40" :initial="current.name[0]" />
              <div class="msg-body">
                <span class="msg-name">{{ themName }}</span>
                <div class="msg-line">
                  <div class="bubble them">{{ m.text }}</div>
                  <span class="msg-time">{{ m.time }}</span>
                </div>
              </div>
            </div>

            <!-- 내 쪽(받은 대화에선 내 AI, 보낸 대화에선 나): 시간 + 말풍선 -->
            <div v-else class="msg-row mine">
              <div class="msg-line mine">
                <span class="msg-time">{{ m.time }}</span>
                <div class="bubble mine">{{ m.text }}</div>
              </div>
            </div>
          </template>

          <!-- 상대 AI 입력중 (보낸 대화 탭) — 점 3개 + 둠칫대는 프사 -->
          <div v-if="aiTyping" class="msg-row them">
            <div class="groove">
              <ProfileAvatar :size="40" :initial="current.name[0]" />
            </div>
            <div class="msg-body">
              <span class="msg-name">{{ themName }}</span>
              <div class="bubble them typing" aria-label="입력중">
                <span class="typing-dot" />
                <span class="typing-dot" />
                <span class="typing-dot" />
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 하단 바 (240:973 — h 81) -->
      <div class="bottom-bar">
        <!-- 받은 대화: 보기 전용 -->
        <div v-if="isReadOnly" class="readonly-field">이 대화는 보기 전용이에요</div>

        <!-- 보낸 대화: 전송 가능 -->
        <form v-else class="send-row" @submit.prevent="send">
          <input
            v-model="draft"
            class="field"
            type="text"
            :placeholder="`${current.name}님의 AI에게 말을 걸어보세요`"
          />
          <button type="submit" class="send">전송</button>
        </form>
      </div>
    </div>

    <!-- 선택된 대화가 없을 때 -->
    <div v-else class="detail empty-detail">
      <p>왼쪽에서 대화를 선택해 주세요</p>
    </div>
  </div>
</template>

<style scoped>
/* AppHeader 높이(100px)를 뺀 화면 전체 */
.inbox-page {
  display: flex;
  height: calc(100vh - 100px);
  min-height: 0;
}

.detail {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.empty-detail {
  align-items: center;
  justify-content: center;
  color: var(--dm-text-muted);
}

/* ── PHead (240:939 — h 100, px 28) ────────────── */
.p-head {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 100px;
  flex-shrink: 0;
  padding: 18px 28px;
  border-bottom: 1px solid var(--dm-border-grey);
}
.p-title {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 1px;
}
.p-name {
  font-size: 17px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.p-sub {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
/* 공개 요청하기 (240:949 — h 44, radius 12) */
.cta {
  height: 44px;
  padding: 0 23px;
  border: none;
  border-radius: 12px;
  background: var(--dm-gradient-brand);
  font-family: inherit;
  font-size: 15px;
  font-weight: 500;
  color: #fff;
  white-space: nowrap;
  cursor: pointer;
  transition: filter 0.2s;
}
.cta:hover {
  filter: brightness(1.05);
}

/* ── 대화 영역 (240:952 — 폭 784, gap 19.6) ────── */
.chat-wrap {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.chat-col {
  display: flex;
  flex-direction: column;
  gap: 14px;
  width: 784px;
  max-width: 100%;
  padding: 28px 32px;
}

/* 안내 배너 (240:953 — 시안 1.4배 스케일을 데스크톱 기준으로 축소) */
.banner {
  width: 100%;
  padding: 12px 16px;
  background: var(--dm-surface-violet-14);
  border: 1px solid var(--dm-border-violet-35);
  border-radius: 14px;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 날짜 구분선 (인스타식 — 가운데 작은 글씨) */
.date-divider {
  align-self: center;
  margin: 8px 0 2px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
}

.msg-row {
  display: flex;
  width: 100%;
}
.msg-row.them {
  justify-content: flex-start;
  gap: 10px;
}
.msg-row.mine {
  justify-content: flex-end;
}

/* 카톡식 메타 — 나 자신과 대화 화면과 동일 패턴 */
.msg-body {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.msg-name {
  margin-bottom: 6px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.msg-line {
  display: flex;
  align-items: flex-end;
  gap: 6px;
}
.msg-line.mine {
  justify-content: flex-end;
}
.msg-time {
  flex-shrink: 0;
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
  padding-bottom: 2px;
}

/* 말풍선 — 메신저 기준 비율 (글자 15px, 패딩 10/16) */
.bubble {
  max-width: 420px;
  padding: 10px 16px;
  font-size: 15px;
  line-height: 22px;
  word-break: break-word;
}
.bubble.them {
  background: var(--dm-surface-white-65);
  border: 1px solid var(--dm-border-violet-35);
  color: var(--dm-text-heading);
  border-radius: 4px 18px 18px 18px;
}
.bubble.mine {
  background: var(--dm-gradient-brand);
  color: #fff;
  border-radius: 18px 4px 18px 18px;
}

/* ── 입력중 표시 — 나 자신과 대화 화면과 동일 ──── */
.groove {
  animation: groove 1.6s ease-in-out infinite;
  align-self: flex-start;
}
@keyframes groove {
  0%,
  60%,
  100% {
    transform: translateY(0) rotate(0deg) scale(1);
  }
  12% {
    transform: translateY(-7px) rotate(-6deg) scale(1.04);
  }
  27% {
    transform: translateY(0) rotate(0deg) scale(0.97);
  }
  40% {
    transform: translateY(-7px) rotate(6deg) scale(1.04);
  }
  52% {
    transform: translateY(0) rotate(0deg) scale(0.97);
  }
}
.bubble.typing {
  display: flex;
  align-items: center;
  gap: 5px;
  min-height: 42px;
}
.typing-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--dm-text-muted);
  animation: typingDot 1.2s ease-in-out infinite;
}
.typing-dot:nth-child(2) {
  animation-delay: 0.2s;
}
.typing-dot:nth-child(3) {
  animation-delay: 0.4s;
}
@keyframes typingDot {
  0%,
  60%,
  100% {
    opacity: 0.25;
    transform: translateY(0);
  }
  30% {
    opacity: 1;
    transform: translateY(-4px);
  }
}

/* ── 하단 바 (240:973 — h 81) ──────────────────── */
.bottom-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  height: 81px;
  flex-shrink: 0;
  background: var(--dm-bg);
  border-top: 1.4px solid var(--dm-border-violet-35);
}

/* 받은 대화: 보기 전용 칸 (240:974 — w 588, h 42) */
.readonly-field {
  display: flex;
  align-items: center;
  width: 588px;
  max-width: calc(100% - 56px);
  height: 42px;
  padding: 0 16px;
  background: var(--dm-surface-violet-10);
  border: 1px solid var(--dm-border-violet-30);
  border-radius: 14px;
  font-size: 14px;
  color: var(--dm-text-muted);
}

/* 보낸 대화: 전송 가능 (같은 크기, 활성 스타일) */
.send-row {
  display: flex;
  gap: 12px;
  width: 588px;
  max-width: calc(100% - 56px);
}
.field {
  flex: 1 0 0;
  min-width: 0;
  height: 42px;
  padding: 0 16px;
  background: var(--dm-surface-white-60);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 14px;
  font-family: inherit;
  font-size: 15px;
  color: var(--dm-text-heading);
  outline: none;
}
.field::placeholder {
  color: var(--dm-text-muted);
}
.field:focus {
  border-color: var(--dm-blue-63);
}
.send {
  height: 42px;
  padding: 0 22px;
  border: none;
  border-radius: 14px;
  background: var(--dm-gradient-brand);
  font-family: inherit;
  font-size: 15px;
  color: #fff;
  white-space: nowrap;
  cursor: pointer;
  transition: filter 0.2s;
}
.send:hover {
  filter: brightness(1.05);
}

/* ── 좁은 화면 대응 ────────────────────────────── */
@media (max-width: 1000px) {
  .inbox-page {
    flex-direction: column;
    height: auto;
  }
  .chat-wrap {
    min-height: 400px;
  }
}
</style>
