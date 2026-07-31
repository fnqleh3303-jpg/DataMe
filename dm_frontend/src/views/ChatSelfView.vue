<!--
  ChatSelfView = 나 자신과 대화 페이지 ('/chat')
  Figma: 238:774 (6-1. 빈 상태 · 추천 질문) / 238:974 (6-2. 이전 대화)

  - 메시지가 없으면: 빈 상태 (둠칫대는 프로필 아바타 + 추천 질문)
  - 메시지가 있으면: 카카오톡처럼 상대(AI) 프사·이름·보낸 시간이 붙는 채팅 목록
  - 사이드바: 대화 목록(스크롤) + 하단 고정 "새 대화하기"

  이전 대화 목록과 대화 내용은 아직 백엔드가 없어서 더미 데이터다.
-->
<script setup>
import { ref, watch, nextTick, onUnmounted } from 'vue'
import ChatSidebar from '@/components/chat/ChatSidebar.vue'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'
import ConfirmModal from '@/components/common/ConfirmModal.vue'
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()

// ── 사용자 정보 (로그인/프로필 기능이 붙으면 교체)
const userName = '민주'
const aiName = `${userName}의 AI`

// 이전 대화 더미 (Figma 238:1207 — API 연결 시 교체)
const histories = ref([
  {
    id: 1,
    title: '친구 사이에서 내 역할',
    date: '7월 20일',
    summary: '친구 관계에서 분위기를 살피고 대화를 이어가는 역할을 분석했어요.',
    messages: [
      {
        id: 11,
        role: 'user',
        text: '친구들 관계에서 나는 주로 어떤 포지션이야?',
        time: '오후 9:12',
        date: '7월 20일 (월)',
      },
      {
        id: 12,
        role: 'ai',
        text: '나는 친구들 사이에서 조용한 분위기 메이커인 편 ㅋㅋ',
        time: '오후 9:12',
        date: '7월 20일 (월)',
        feedback: null,
      },
      {
        id: 13,
        role: 'user',
        text: '왜 그렇게 생각했자?',
        time: '오후 9:13',
        date: '7월 20일 (월)',
      },
      {
        id: 14,
        role: 'ai',
        text: '대화량 자체는 적은데 내가 말하고 나면 친구들 대화가 더 활발해지는 경향이 있어 ㅋㅋ',
        time: '오후 9:13',
        date: '7월 20일 (월)',
        feedback: null,
      },
    ],
  },
  {
    id: 2,
    title: '최근 달라진 말투',
    date: '7월 18일',
    summary: '최근 질문이 늘어난 이유와 관계별 말투 변화를 살펴봤어요.',
    messages: [
      {
        id: 21,
        role: 'user',
        text: '최근 내 말투가 달라졌을까?',
        time: '오후 3:41',
        date: '7월 18일 (토)',
      },
      {
        id: 22,
        role: 'ai',
        text: '요즘 질문형 문장이 늘었어. 상대 이야기를 더 끌어내려는 쪽으로 변한 것 같아!',
        time: '오후 3:41',
        date: '7월 18일 (토)',
        feedback: null,
      },
    ],
  },
  {
    id: 3,
    title: '설명이 길어지는 관계',
    date: '7월 12일',
    summary: '특정 상대에게 설명이 길어지는 대화 패턴을 확인했어요.',
    messages: [
      {
        id: 31,
        role: 'user',
        text: '나는 왜 이 사람에게만 설명이 길어질까?',
        time: '오전 11:05',
        date: '7월 12일 (일)',
      },
      {
        id: 32,
        role: 'ai',
        text: '그 상대와 대화할 땐 오해를 줄이려고 배경 설명을 먼저 하는 패턴이 있어.',
        time: '오전 11:06',
        date: '7월 12일 (일)',
        feedback: null,
      },
    ],
  },
])

// ── 현재 대화
const messages = ref([])
const selectedId = ref(null) // 사이드바에서 열어둔 대화 id
const draft = ref('')
let nextId = 100

// AI 가 답을 준비하는 중인지 (카톡의 "입력중..." 표시)
const aiTyping = ref(false)
let replyTimer = null

// 채팅 영역 자동 스크롤 (새 메시지/입력중 표시가 생기면 맨 아래로)
const bodyEl = ref(null)
watch([() => messages.value.length, aiTyping], async () => {
  await nextTick()
  bodyEl.value?.scrollTo({ top: bodyEl.value.scrollHeight, behavior: 'smooth' })
})

function cancelPendingReply() {
  clearTimeout(replyTimer)
  replyTimer = null
  aiTyping.value = false
}
onUnmounted(cancelPendingReply)

// 추천 질문 (Figma 238:948)
const suggestions = [
  '나는 왜 이 사람에게만 설명이 길어질까?',
  '친구와 있을 때 나는 어떤 역할을 할까?',
  '최근 내 말투가 달라졌을까?',
]

// '오후 2:07' 형태 (카카오톡식)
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
  if (!text) return
  messages.value.push({ id: nextId++, role: 'user', text, time: formatTime(), date: formatDate() })
  draft.value = ''

  // 답변 준비중 표시 → 잠시 후 임시 응답
  // TODO: 백엔드 AI 응답 API 연결 (api/chat.js) — 응답이 오면 aiTyping 을 끄고 push
  cancelPendingReply()
  aiTyping.value = true
  replyTimer = setTimeout(() => {
    messages.value.push({
      id: nextId++,
      role: 'ai',
      text: '아직 진짜 답변을 배우는 중이야. 백엔드가 연결되면 내 말투로 대답해줄게 ㅎㅎ',
      time: formatTime(),
      date: formatDate(),
      feedback: null,
    })
    aiTyping.value = false
  }, 2200)
}

function askSuggestion(question) {
  draft.value = question
  send()
}

function startNewChat() {
  cancelPendingReply() // 준비중이던 임시 응답이 새 대화에 끼어들지 않게
  messages.value = []
  selectedId.value = null
}

function openHistory(history) {
  cancelPendingReply()
  // 복사해서 열기 (화면에서 지워도 원본 목록은 유지)
  messages.value = history.messages.map((m) => ({ ...m }))
  selectedId.value = history.id
}

/*
  ── 대화 삭제 ────────────────────────────────
  되돌릴 수 없으니 바로 지우지 않고 먼저 물어본다.
  휴지통을 누르면 지울 대화를 기억해 두고 확인 상자를 띄운다.
*/
const pendingDelete = ref(null)

function askDelete(id) {
  pendingDelete.value = histories.value.find((h) => h.id === id) ?? null
}

function confirmDelete() {
  const target = pendingDelete.value
  pendingDelete.value = null
  if (!target) return

  histories.value = histories.value.filter((h) => h.id !== target.id)
  // 열려 있던 대화를 지우면 새 대화 상태로 돌아간다
  if (selectedId.value === target.id) startNewChat()
  // TODO: 백엔드 삭제 API 연결
  toast.show(`“${target.title}” 대화를 삭제했어요.`)
}

function setFeedback(message, value) {
  // 같은 버튼을 다시 누르면 취소
  message.feedback = message.feedback === value ? null : value
  // TODO: 백엔드 피드백 API 연결
}
</script>

<template>
  <!-- AppHeader(100px)를 뺀 나머지 화면을 꽉 채우고, 스크롤은 채팅 영역 안에서만 -->
  <div class="chat-page">
    <ChatSidebar
      :histories="histories"
      :selected-id="selectedId"
      @select="openHistory"
      @delete="askDelete"
      @new="startNewChat"
    />

    <div class="main">
      <!-- ── 본문 ─────────────────────────────── -->
      <div ref="bodyEl" class="body">
        <!-- 빈 상태 (Figma 238:934) -->
        <div v-if="messages.length === 0" class="empty-col">
          <!-- 내 프로필 사진이 AI 처럼 신나서 둠칫둠칫 -->
          <div class="groove">
            <ProfileAvatar :size="64" :initial="userName[0]" ring />
          </div>
          <h1 class="empty-title">나를 닮은 AI와 대화해요</h1>
          <p class="empty-sub">내 대화 데이터를 기반으로 나에 대해 이야기해요.</p>

          <p class="suggest-label">추천 질문</p>
          <div class="suggestions">
            <button
              v-for="q in suggestions"
              :key="q"
              type="button"
              class="suggestion"
              @click="askSuggestion(q)"
            >
              {{ q }}
            </button>
          </div>
        </div>

        <!-- 대화 상태 (Figma 238:1280 + 카카오톡식 메타) -->
        <div v-else class="chat-col">
          <p class="chat-notice">나의 AI와 대화를 나눈 내역이에요.</p>

          <template v-for="(m, i) in messages" :key="m.id">
            <!-- 날짜가 바뀌면 인스타처럼 가운데에 날짜 표시 -->
            <p v-if="m.date && m.date !== messages[i - 1]?.date" class="date-divider">
              {{ m.date }}
            </p>

            <!-- AI(상대방): 프사 + 이름 + 말풍선 + 시간 -->
            <div v-if="m.role === 'ai'" class="row ai">
              <ProfileAvatar :size="40" :initial="userName[0]" />
              <div class="msg-body">
                <span class="msg-name">{{ aiName }}</span>
                <div class="msg-line">
                  <div class="bubble ai">{{ m.text }}</div>
                  <span class="msg-time">{{ m.time }}</span>
                </div>
                <!-- 좋아요/싫어요 (238:1321 / 238:1296) -->
                <div class="feedback">
                  <button
                    type="button"
                    class="fb-btn up"
                    :class="{ on: m.feedback === 'up' }"
                    aria-label="좋아요"
                    @click="setFeedback(m, 'up')"
                  >
                    <svg
                      width="31"
                      height="31"
                      viewBox="0 0 32 32"
                      fill="none"
                      xmlns="http://www.w3.org/2000/svg"
                    >
                      <path
                        d="M10.8546 22.7504H7.14961C6.43164 22.7504 5.84961 22.1684 5.84961 21.4504V14.9504C5.84961 14.2324 6.43164 13.6504 7.14961 13.6504H10.8546C10.9623 13.6504 11.0496 13.7377 11.0496 13.8454V22.5554C11.0496 22.6631 10.9623 22.7504 10.8546 22.7504Z"
                        stroke="currentColor"
                        stroke-width="1.3"
                        stroke-linecap="round"
                      />
                      <path
                        d="M11.0498 14.9496L13.5126 10.0241C13.6028 9.84359 13.6498 9.64454 13.6498 9.44272V7.14961C13.6498 6.43164 14.2318 5.84961 14.9498 5.84961C16.3857 5.84961 17.5498 7.01367 17.5498 8.44961V13.6496"
                        stroke="currentColor"
                        stroke-width="1.3"
                        stroke-linecap="round"
                      />
                      <path
                        d="M14.9498 13.6504H22.7462C23.6126 13.6504 24.2366 14.482 23.9943 15.3139L21.7226 23.1139C21.5609 23.6688 21.0524 24.0504 20.4744 24.0504H15.4883C15.1435 24.0504 14.8128 23.9134 14.569 23.6696L14.0306 23.1312C13.7868 22.8874 13.4561 22.7504 13.1113 22.7504H11.0498"
                        stroke="currentColor"
                        stroke-width="1.3"
                        stroke-linecap="round"
                      />
                    </svg>
                  </button>
                  <button
                    type="button"
                    class="fb-btn down"
                    :class="{ on: m.feedback === 'down' }"
                    aria-label="싫어요"
                    @click="setFeedback(m, 'down')"
                  >
                    <svg
                      width="31"
                      height="31"
                      viewBox="0 0 32 32"
                      fill="none"
                      xmlns="http://www.w3.org/2000/svg"
                    >
                      <path
                        d="M20.3446 8.4498L24.0496 8.4498C24.7676 8.4498 25.3496 9.03183 25.3496 9.7498L25.3496 16.2498C25.3496 16.9678 24.7676 17.5498 24.0496 17.5498L20.3446 17.5498C20.2369 17.5498 20.1496 17.4625 20.1496 17.3548L20.1496 8.6448C20.1496 8.53711 20.2369 8.4498 20.3446 8.4498Z"
                        stroke="currentColor"
                        stroke-width="1.3"
                        stroke-linecap="round"
                      />
                      <path
                        d="M20.1504 16.2496L17.6876 21.1751C17.5974 21.3556 17.5504 21.5547 17.5504 21.7565L17.5504 24.0496C17.5504 24.7676 16.9684 25.3496 16.2504 25.3496C14.8144 25.3496 13.6504 24.1855 13.6504 22.7496L13.6504 17.5496"
                        stroke="currentColor"
                        stroke-width="1.3"
                        stroke-linecap="round"
                      />
                      <path
                        d="M16.2504 17.5498L8.45403 17.5498C7.58757 17.5498 6.9636 16.7182 7.20589 15.8863L9.47764 8.08628C9.63926 7.53138 10.1478 7.1498 10.7258 7.1498L15.7119 7.1498C16.0567 7.1498 16.3874 7.28677 16.6312 7.53056L17.1696 8.06904C17.4134 8.31284 17.7441 8.4498 18.0889 8.4498L20.1504 8.4498"
                        stroke="currentColor"
                        stroke-width="1.3"
                        stroke-linecap="round"
                      />
                    </svg>
                  </button>
                </div>
              </div>
            </div>

            <!-- 나: 시간 + 말풍선 (오른쪽 정렬) -->
            <div v-else class="row user">
              <div class="msg-line user">
                <span class="msg-time">{{ m.time }}</span>
                <div class="bubble user">{{ m.text }}</div>
              </div>
            </div>
          </template>

          <!-- AI 입력중... (카톡처럼 프사 + 점 3개 말풍선, 프사는 둠칫둠칫) -->
          <div v-if="aiTyping" class="row ai">
            <div class="groove">
              <ProfileAvatar :size="40" :initial="userName[0]" />
            </div>
            <div class="msg-body">
              <span class="msg-name">{{ aiName }}</span>
              <div class="bubble ai typing" aria-label="입력중">
                <span class="typing-dot" />
                <span class="typing-dot" />
                <span class="typing-dot" />
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- ── 입력바 (Figma 238:961) ───────────── -->
      <div class="input-bar">
        <form class="in-row" @submit.prevent="send">
          <input
            v-model="draft"
            class="field"
            type="text"
            placeholder="나와 자유롭게 대화해보세요"
          />
          <button type="submit" class="send">전송</button>
        </form>
      </div>
    </div>

    <!-- 휴지통을 누르면 바로 지우지 않고 한 번 물어본다 -->
    <ConfirmModal
      :open="!!pendingDelete"
      title="이 대화를 삭제할까요?"
      :message="pendingDelete ? `“${pendingDelete.title}” 대화가 목록에서 사라져요.` : ''"
      note="삭제한 대화는 다시 볼 수 없어요."
      confirm-label="삭제"
      cancel-label="취소"
      danger
      @confirm="confirmDelete"
      @cancel="pendingDelete = null"
    />
  </div>
</template>

<style scoped>
/* AppHeader 높이(100px)를 뺀 화면 전체. 페이지 스크롤 대신 내부 스크롤을 쓴다 */
.chat-page {
  display: flex;
  height: calc(100vh - 100px);
  min-height: 0;
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
}

/* ── 빈 상태 (238:934 — 폭 676, py 52) ─────────── */
.empty-col {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 676px;
  max-width: 100%;
  padding: 52px 31.2px;
}

/* AI 가 신난 듯 둠칫둠칫 — 두 번 튀고 한 박자 쉰다 */
.groove {
  animation: groove 1.6s ease-in-out infinite;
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

.empty-title {
  margin-top: 20px;
  font-size: 20px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
}
.empty-sub {
  margin-top: 8px;
  font-size: 15px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}

.suggest-label {
  margin-top: 44px;
  width: 100%;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.suggestions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 14px;
  width: 100%;
}
/* 추천 질문 카드 (238:949 — 데스크톱 기준으로 축소) */
.suggestion {
  display: flex;
  align-items: center;
  height: 56px;
  padding: 16px 18px;
  background: var(--dm-surface-white-60);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 14px;
  font-family: inherit;
  font-size: 15px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: left;
  cursor: pointer;
  transition: background 0.2s;
}
.suggestion:hover {
  background: var(--dm-white-85);
}

/* ── 대화 상태 (238:1280 — 폭 780, py 26, gap 20.8) ── */
.chat-col {
  display: flex;
  flex-direction: column;
  gap: 14px;
  width: 780px;
  max-width: 100%;
  padding: 26px 20px;
}

/* 맨 위 안내 문구 (카카오톡 공지처럼 가운데 알약) */
.chat-notice {
  align-self: center;
  padding: 8px 16px;
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-violet-12);
  font-size: 13px;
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

.row {
  display: flex;
  width: 100%;
}
.row.ai {
  justify-content: flex-start;
  gap: 10px;
}
.row.user {
  justify-content: flex-end;
}

/* 상대(AI) 메시지의 이름/시간 메타 */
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
.msg-line.user {
  justify-content: flex-end;
}
.msg-time {
  flex-shrink: 0;
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
  padding-bottom: 2px;
}

/* 말풍선 — 메신저 기준 비율 (글자 15px, 패딩 10/16). 시안 1.3배 스케일 축소 */
.bubble {
  max-width: 420px;
  padding: 10px 16px;
  font-size: 15px;
  line-height: 22px;
  word-break: break-word;
}
/* 유저: 그라데이션, 오른쪽 위 모서리만 뾰족 (238:1282) */
.bubble.user {
  background: var(--dm-gradient-brand);
  color: #fff;
  border-radius: 18px 4px 18px 18px;
}
/* AI: 흰 배경 + 볼드, 왼쪽 위 모서리만 뾰족 (238:1285) */
.bubble.ai {
  background: var(--dm-surface-white-65);
  border: 1px solid var(--dm-border-violet-40);
  color: var(--dm-text-heading);
  font-weight: 700;
  border-radius: 4px 18px 18px 18px;
}

/* ── AI 입력중 말풍선 — 점 3개가 카톡처럼 차례로 통통 ── */
.bubble.typing {
  display: flex;
  align-items: center;
  gap: 5px;
  /* 점 3개가 글줄 높이와 비슷하게 보이도록 */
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

/* ── 좋아요/싫어요 — 누르면 손이 움찔하며 보라색으로 강조 ── */
.feedback {
  display: flex;
  gap: 2px;
  margin-top: 6px;
}
.fb-btn {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    color 0.2s,
    background 0.2s;
}
.fb-btn:hover {
  color: var(--dm-blue-63);
}
.fb-btn svg {
  display: block;
}
/* 눌린 상태: 보라 배경 알약 + 보라 아이콘 */
.fb-btn.on {
  background: var(--dm-blue-81-22);
  color: var(--dm-blue-63);
}
/* 누르는 순간 손이 움찔 (좋아요는 위로 치켜들고, 싫어요는 아래로 꾹) */
.fb-btn.up.on svg {
  animation: thumbUpPop 0.45s cubic-bezier(0.3, 1.6, 0.5, 1);
}
.fb-btn.down.on svg {
  animation: thumbDownPop 0.45s cubic-bezier(0.3, 1.6, 0.5, 1);
}
@keyframes thumbUpPop {
  0% {
    transform: none;
  }
  35% {
    transform: translateY(-5px) rotate(-16deg) scale(1.3);
  }
  70% {
    transform: translateY(1px) rotate(5deg) scale(1.05);
  }
  100% {
    transform: none;
  }
}
@keyframes thumbDownPop {
  0% {
    transform: none;
  }
  35% {
    transform: translateY(5px) rotate(16deg) scale(1.3);
  }
  70% {
    transform: translateY(-1px) rotate(-5deg) scale(1.05);
  }
  100% {
    transform: none;
  }
}

/* ── 입력바 (238:961 — h 100) ──────────────────── */
.input-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100px;
  flex-shrink: 0;
  background: var(--dm-bg);
  border-top: 1px solid var(--dm-border-violet-40);
}
.in-row {
  display: flex;
  gap: 12px;
  height: 45px;
  width: 960px;
  max-width: 100%;
  padding: 0 30px;
}
.field {
  flex: 1 0 0;
  min-width: 0;
  height: 45px;
  padding: 0 18px;
  background: var(--dm-surface-white-60);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 16px;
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
  height: 100%;
  padding: 0 26px;
  border: none;
  border-radius: 16px;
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
  .chat-page {
    flex-direction: column;
    height: auto;
  }
  .body {
    min-height: 400px;
  }
}
</style>
