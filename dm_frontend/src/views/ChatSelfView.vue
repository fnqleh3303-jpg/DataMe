<!--
  ChatSelfView = 나 자신과 대화 페이지 ('/chat')
  Figma: 238:774 (6-1. 빈 상태 · 추천 질문) / 238:974 (6-2. 이전 대화)

  두 시안은 같은 화면의 두 상태라서 하나의 뷰로 구현했다.
    - 메시지가 없으면: 빈 상태 (아이콘 + 추천 질문)
    - 메시지가 있으면: 채팅 목록 (유저=그라데이션 / AI=흰 말풍선 + 좋아요·싫어요)

  이전 대화 목록과 대화 내용은 아직 백엔드가 없어서 시안 속 더미 데이터다.
-->
<script setup>
import { ref } from 'vue'
import ChatSidebar from '@/components/chat/ChatSidebar.vue'
import iconChat from '@/assets/icons/chat-solid.svg'
import iconThumbUp from '@/assets/icons/thumb-up.svg'
import iconThumbDown from '@/assets/icons/thumb-down.svg'

// ── 사이드바 상태
const activeTab = ref('new') // 'new' | 'history'

// 이전 대화 더미 (Figma 238:1207 — API 연결 시 교체)
const histories = ref([
  {
    id: 1,
    title: '친구 사이에서 내 역할',
    date: '7월 20일',
    summary: '친구 관계에서 분위기를 살피고 대화를 이어가는 역할을 분석했어요.',
    messages: [
      { id: 11, role: 'user', text: '친구들 관계에서 나는 주로 어떤 포지션이야?' },
      { id: 12, role: 'ai', text: '나는 친구들 사이에서 조용한 분위기 메이커인 편 ㅋㅋ', feedback: null },
      { id: 13, role: 'user', text: '왜 그렇게 생각했자?' },
      {
        id: 14,
        role: 'ai',
        text: '대화량 자체는 적은데 내가 말하고 나면 친구들 대화가 더 활발해지는 경향이 있어 ㅋㅋ',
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
      { id: 21, role: 'user', text: '최근 내 말투가 달라졌을까?' },
      {
        id: 22,
        role: 'ai',
        text: '요즘 질문형 문장이 늘었어. 상대 이야기를 더 끌어내려는 쪽으로 변한 것 같아!',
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
      { id: 31, role: 'user', text: '나는 왜 이 사람에게만 설명이 길어질까?' },
      {
        id: 32,
        role: 'ai',
        text: '그 상대와 대화할 땐 오해를 줄이려고 배경 설명을 먼저 하는 패턴이 있어.',
        feedback: null,
      },
    ],
  },
])

// ── 현재 대화
const messages = ref([])
const draft = ref('')
let nextId = 100

// 추천 질문 (Figma 238:948)
const suggestions = [
  '나는 왜 이 사람에게만 설명이 길어질까?',
  '친구와 있을 때 나는 어떤 역할을 할까?',
  '최근 내 말투가 달라졌을까?',
]

function send() {
  const text = draft.value.trim()
  if (!text) return
  messages.value.push({ id: nextId++, role: 'user', text })
  draft.value = ''
  // TODO: 백엔드 AI 응답 API 연결 (api/chat.js)
}

function askSuggestion(question) {
  draft.value = question
  send()
}

function changeTab(tab) {
  activeTab.value = tab
  if (tab === 'new') {
    // 새 대화 시작 → 빈 상태로
    messages.value = []
  }
}

function openHistory(history) {
  // 복사해서 열기 (화면에서 지워도 원본 목록은 유지)
  messages.value = history.messages.map((m) => ({ ...m }))
}

function deleteHistory(id) {
  histories.value = histories.value.filter((h) => h.id !== id)
  // TODO: 백엔드 삭제 API 연결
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
      :active-tab="activeTab"
      :histories="histories"
      @change-tab="changeTab"
      @select="openHistory"
      @delete="deleteHistory"
    />

    <div class="main">
      <!-- ── 본문 ─────────────────────────────── -->
      <div class="body">
        <!-- 빈 상태 (Figma 238:934) -->
        <div v-if="messages.length === 0" class="empty-col">
          <div class="empty-icon">
            <img :src="iconChat" alt="" class="empty-glyph" />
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

        <!-- 대화 상태 (Figma 238:1280) -->
        <div v-else class="chat-col">
          <div v-for="m in messages" :key="m.id" class="row" :class="m.role">
            <div class="bubble" :class="m.role">{{ m.text }}</div>

            <!-- AI 답변 옆 좋아요/싫어요 (238:1321 / 238:1296) -->
            <div v-if="m.role === 'ai'" class="feedback">
              <button
                type="button"
                class="fb-btn"
                :class="{ on: m.feedback === 'up' }"
                aria-label="좋아요"
                @click="setFeedback(m, 'up')"
              >
                <img :src="iconThumbUp" alt="" width="31" height="31" />
              </button>
              <button
                type="button"
                class="fb-btn"
                :class="{ on: m.feedback === 'down' }"
                aria-label="싫어요"
                @click="setFeedback(m, 'down')"
              >
                <img :src="iconThumbDown" alt="" width="31" height="31" />
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- ── 입력바 (Figma 238:961) ───────────── -->
      <div class="input-bar">
        <form class="in-row" @submit.prevent="send">
          <input v-model="draft" class="field" type="text" placeholder="나와 자유롭게 대화해보세요" />
          <button type="submit" class="send">전송</button>
        </form>
      </div>
    </div>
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
/* 아이콘 원 72.8 + 글리프 31.2 (238:935) */
.empty-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 72.8px;
  height: 72.8px;
  border-radius: 50%;
  background: var(--dm-gradient-chat-icon);
}
.empty-glyph {
  display: block;
  width: 31.2px;
  height: 31.2px;
}
.empty-title {
  margin-top: 20.8px;
  font-size: 20.8px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
}
.empty-sub {
  margin-top: 7.8px;
  font-size: 18.2px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}

.suggest-label {
  margin-top: 52px;
  width: 100%;
  font-size: 16.9px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.suggestions {
  display: flex;
  flex-direction: column;
  gap: 10.4px;
  margin-top: 15.6px;
  width: 100%;
}
/* 추천 질문 카드 (238:949 — h 70.2, radius 15.6) */
.suggestion {
  display: flex;
  align-items: center;
  height: 70.2px;
  padding: 18.2px 20.8px;
  background: var(--dm-surface-white-60);
  border: 1.3px solid var(--dm-border-violet-40);
  border-radius: 15.6px;
  font-family: inherit;
  font-size: 18.2px;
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
  gap: 20.8px;
  width: 780px;
  max-width: 100%;
  padding: 26px 20.8px;
}
.row {
  display: flex;
  align-items: flex-end;
  width: 100%;
}
.row.user {
  justify-content: flex-end;
}
.row.ai {
  justify-content: flex-start;
}

.bubble {
  max-width: 482px;
  padding: 15.6px 20.8px;
  font-size: 18.2px;
  line-height: 28.6px;
  word-break: break-word;
}
/* 유저: 그라데이션, 오른쪽 위 모서리만 뾰족 (238:1282) */
.bubble.user {
  background: var(--dm-gradient-brand);
  color: #fff;
  border-radius: 20.8px 5.2px 20.8px 20.8px;
}
/* AI: 흰 배경 + 볼드, 왼쪽 위 모서리만 뾰족 (238:1285) */
.bubble.ai {
  background: var(--dm-surface-white-65);
  border: 1.3px solid var(--dm-border-violet-40);
  color: var(--dm-text-heading);
  font-weight: 700;
  border-radius: 5.2px 20.8px 20.8px 20.8px;
}

/* AI 말풍선 오른쪽 아래의 좋아요/싫어요 */
.feedback {
  display: flex;
  flex-shrink: 0;
  margin-left: 2px;
}
.fb-btn {
  display: grid;
  place-items: center;
  width: 31.2px;
  height: 31.2px;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  opacity: 0.9;
  transition: opacity 0.2s, transform 0.1s;
}
.fb-btn:hover {
  opacity: 0.6;
}
.fb-btn.on {
  opacity: 1;
  transform: scale(1.1);
}
.fb-btn img {
  display: block;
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
  padding: 0 24px;
  background: var(--dm-surface-white-60);
  border: 1.5px solid var(--dm-border-violet-40);
  border-radius: 18px;
  font-family: inherit;
  font-size: 19.5px;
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
  padding: 0 30px;
  border: none;
  border-radius: 18px;
  background: var(--dm-gradient-brand);
  font-family: inherit;
  font-size: 19.5px;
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
