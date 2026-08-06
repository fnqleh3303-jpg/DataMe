<!--
  ShareRequestsView = 공개 요청 페이지 ('/share-requests')
  Figma: 244:896 (7-3. 보낸 목록) / 244:1004 (7-5. 받은 목록) — 같은 화면의 두 탭

  메시지함 사이드바의 "공개 요청" 버튼으로 들어온다.
  - 보낸 요청: 내가 남에게 보낸 대화 공개 요청 (대기중/승인됨/거절됨 + 취소·보기)
  - 받은 요청: 남이 나에게 보낸 요청 (승인/거절)

  백엔드 연결 (public-request-controller)
    · GET    /public-requests/sent · received
    · POST   /public-requests/{id}/approve · reject
    · DELETE /public-requests/{id}                  (보낸 요청 취소)

  ⚠️ 요청 응답에는 상대 "이름" 이 없다 (requesterId · approverId 만 온다).
     그래서 친구 AI 대화 목록(GET /persona-chats)을 함께 받아
     personaChatId 로 맞춰 이름·사진을 채운다.

  ⚠️ 공개하려는 대화 내용도 요청 응답에 없다. 카드를 열 때
     GET /persona-chats/{id} 로 받아 요청 범위(start~end)만 잘라 보여준다.
-->
<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import iconMessage from '@/assets/icons/message.svg'
import * as requestApi from '@/api/publicRequest'
import * as personaApi from '@/api/personaChat'
import { useToastStore } from '@/stores/toast'

const route = useRoute()
const router = useRouter()
const toast = useToastStore()

/*
  알림에서 넘어오면 어느 탭을 볼지 주소에 실려 온다 (?tab=received).
  (백엔드는 /public-requests/received 로 보내고, 라우터가 여기로 바꿔 준다)
*/
const activeTab = ref(route.query.tab === 'received' ? 'received' : 'sent')
// 주소로 탭을 정해서 들어왔으면 아래 자동 선택이 그걸 덮어쓰지 않게 한다
const tabFromQuery = !!route.query.tab
const loading = ref(true)
const loadError = ref('')

const sentRequests = ref([])
const receivedRequests = ref([])

const statusLabel = { pending: '대기중', approved: '승인됨', rejected: '거절됨' }

// ── 표기 도우미 ──────────────────────────────
// 이름 표시 — 익명에는 "님"을 붙이지 않는다 ("익명님" 은 어색하다)
function withHonorific(name) {
  if (!name) return ''
  return name === '익명' ? name : `${name}님`
}

function formatDate(iso) {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  return `${date.getMonth() + 1}월 ${date.getDate()}일`
}

function formatAgo(iso) {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  const minutes = Math.floor((Date.now() - date.getTime()) / 60000)
  if (minutes < 1) return '방금 요청'
  if (minutes < 60) return `${minutes}분 전 요청`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}시간 전 요청`
  const days = Math.floor(hours / 24)
  if (days === 1) return '어제 요청'
  return `${formatDate(iso)}에 요청`
}

// 무엇을 공개하려는 요청인지 한 줄로
function scopeText(req) {
  const prefix = req.anonymous ? '익명으로 ' : ''
  return req.scopeType === 'period'
    ? `${prefix}기간 내 대화 공개 요청`
    : `${prefix}대화 일부 공개 요청`
}

/*
  ── 목록 불러오기 ────────────────────────────
  요청 두 목록과 대화 두 목록을 함께 받아 이름을 붙인다.
    보낸 요청  → 내가 방문자인 대화(type=send)   의 partner = 승인자
    받은 요청  → 내가 주인인 대화(type=receive) 의 partner = 요청자
*/
async function load() {
  loading.value = true
  loadError.value = ''

  const [sent, received, sendChats, receiveChats] = await Promise.all([
    requestApi.getSentRequests().catch(() => null),
    requestApi.getReceivedRequests().catch(() => null),
    personaApi.getChats('send', undefined, 50).catch(() => ({ items: [] })),
    personaApi.getChats('receive', undefined, 50).catch(() => ({ items: [] })),
  ])

  if (!sent && !received) {
    loading.value = false
    loadError.value = '공개 요청을 불러오지 못했어요.'
    return
  }

  // personaChatId → 상대 정보
  const partnerOf = (items) =>
    new Map(
      (items ?? []).map((chat) => [
        chat.personaChatId,
        { name: chat.partner?.nickname || '익명', imageUrl: chat.partner?.userImageUrl || '' },
      ]),
    )
  const sendPartners = partnerOf(sendChats?.items)
  const receivePartners = partnerOf(receiveChats?.items)

  sentRequests.value = (sent ?? []).map((req) => {
    const partner = sendPartners.get(req.personaChatId)
    const respondedText =
      req.status === 'approved'
        ? ` · ${formatDate(req.respondedAt)} 승인됨`
        : req.status === 'rejected'
          ? ` · ${formatDate(req.respondedAt)} 거절됨`
          : ''
    return {
      id: req.requestId,
      chatId: req.personaChatId,
      name: partner?.name ?? '상대',
      imageUrl: partner?.imageUrl ?? '',
      desc: scopeText(req),
      status: req.status,
      dateLine: `${formatDate(req.requestedAt)}에 요청${respondedText}`,
      message:
        req.status === 'approved'
          ? `${withHonorific(partner?.name)}이 공개를 승인했어요. 아래 대화가 공개돼 있어요.`
          : '',
      startMessageId: req.startMessageId,
      endMessageId: req.endMessageId,
    }
  })

  receivedRequests.value = (received ?? []).map((req) => {
    const partner = receivePartners.get(req.personaChatId)
    const name = partner?.name ?? '익명'
    return {
      id: req.requestId,
      chatId: req.personaChatId,
      name,
      imageUrl: partner?.imageUrl ?? '',
      title: `${withHonorific(name)}의 요청`,
      desc: scopeText(req),
      timeAgo: formatAgo(req.requestedAt),
      message:
        name === '익명'
          ? '누군가가 나의 디지털 AI와 나눈 대화를 공개하고 싶어해요.'
          : `${withHonorific(name)}이 나의 디지털 AI와 나눈 대화를 공개하고 싶어해요.`,
      status: req.status,
      startMessageId: req.startMessageId,
      endMessageId: req.endMessageId,
      // 서버에 "확인했는지" 표시가 없어, 아직 답하지 않은 요청을 새 요청으로 본다
      isNew: req.status === 'pending',
    }
  })

  // 답해야 할 요청이 있으면 그 탭부터 보여준다 (주소로 정해 들어왔으면 그대로 둔다)
  if (!tabFromQuery && receivedRequests.value.some((req) => req.status === 'pending')) {
    activeTab.value = 'received'
  }

  loading.value = false
}

onMounted(load)

// 받은 요청 탭에 새 요청이 있으면 토글에 점을 찍는다
const hasNewReceived = computed(() => receivedRequests.value.some((r) => r.isNew))

/*
  ── 요청 상세 ────────────────────────────────
  같은 상자를 두 곳에서 쓴다.
    'received' — 남이 나에게 보낸 요청. 읽고 나서 수락·거절한다
    'sent'     — 내가 보낸 요청이 승인된 경우. 공개된 대화만 본다 (버튼 없음)
*/
const picked = ref(null)
const pickedKind = ref('received')
// 열어 본 대화의 메시지 (요청 범위만 잘라 담는다)
const pickedMessages = ref([])
const messagesLoading = ref(false)
const acting = ref(false)

/*
  요청이 가리키는 구간만 잘라 온다.
  mine = 내 쪽 말풍선.
    받은 요청: 내 AI 답변(ai)이 내 쪽 — 상대가 내 AI 와 나눈 대화라서
    보낸 요청: 내가 보낸 질문(user)이 내 쪽 — 내가 상대의 AI 와 나눈 대화라서
*/
async function loadPickedMessages(req, kind) {
  pickedMessages.value = []
  messagesLoading.value = true
  try {
    const detail = await personaApi.getChat(req.chatId)
    const all = detail.messages ?? []
    const startIndex = all.findIndex((m) => m.messageId === req.startMessageId)
    const endIndex = all.findIndex((m) => m.messageId === req.endMessageId)
    const sliced =
      startIndex >= 0 && endIndex >= startIndex ? all.slice(startIndex, endIndex + 1) : all

    pickedMessages.value = sliced.map((m) => ({
      mine: kind === 'sent' ? m.role === 'user' : m.role === 'ai',
      text: m.content,
      time: new Date(m.createdAt).toLocaleTimeString('ko-KR', {
        hour: '2-digit',
        minute: '2-digit',
        hour12: false,
      }),
    }))
  } catch {
    pickedMessages.value = []
  } finally {
    messagesLoading.value = false
  }
}

function openRequest(req) {
  picked.value = req
  pickedKind.value = 'received'
  req.isNew = false
  loadPickedMessages(req, 'received')
}

/*
  승인된 내 요청의 "공개된 대화 보기" — 받은 요청과 같은 상자를 띄운다.
  이미 승인이 끝났으니 수락·거절 버튼은 넣지 않는다.
*/
function viewSharedChat(req) {
  picked.value = req
  pickedKind.value = 'sent'
  loadPickedMessages(req, 'sent')
}

function closeDetail() {
  picked.value = null
  pickedMessages.value = []
}

/*
  상자 제목의 방향. 요청은 "보낸 사람 → 받은 사람" 순으로 읽는다.
    받은 요청: 최유진님 → 나
    보낸 요청: 나 → 이순신님
*/
const detailFrom = computed(() =>
  pickedKind.value === 'sent' ? '나' : withHonorific(picked.value?.name),
)
const detailTo = computed(() =>
  pickedKind.value === 'sent' ? withHonorific(picked.value?.name) : '나',
)

/*
  말풍선 이름표.
    받은 요청: 상대(요청자) ↔ 내 AI — 그 사람이 내 AI 와 나눈 대화라서
    보낸 요청: 나 ↔ 상대의 AI      — 내가 그 사람의 AI 와 나눈 대화라서
*/
const mineLabel = computed(() => (pickedKind.value === 'sent' ? '나' : '내 AI'))
const themLabel = computed(() =>
  pickedKind.value === 'sent' ? `${picked.value?.name}의 AI` : (picked.value?.name ?? ''),
)

// ── 응답 (승인 · 거절 · 취소) ────────────────
async function respond(req, kind) {
  if (acting.value) return
  acting.value = true
  try {
    if (kind === 'approve') await requestApi.approveRequest(req.id)
    else await requestApi.rejectRequest(req.id)

    receivedRequests.value = receivedRequests.value.filter((r) => r.id !== req.id)
    closeDetail()
    toast.show(kind === 'approve' ? '대화 공개를 승인했어요.' : '요청을 거절했어요.')
  } catch (error) {
    toast.show(error?.message ?? '처리하지 못했어요.')
  } finally {
    acting.value = false
  }
}

const approve = (req) => respond(req, 'approve')
const decline = (req) => respond(req, 'reject')

async function cancelRequest(req) {
  if (acting.value) return
  acting.value = true

  const before = sentRequests.value
  sentRequests.value = sentRequests.value.filter((r) => r.id !== req.id)
  try {
    await requestApi.cancelRequest(req.id)
    toast.show('요청을 취소했어요.')
  } catch (error) {
    sentRequests.value = before
    toast.show(error?.message ?? '요청을 취소하지 못했어요.')
  } finally {
    acting.value = false
  }
}
</script>
<template>
  <div class="page">
    <div class="column">
      <!-- 타이틀 + 메시지함으로 돌아가기 (244:944 / 244:998) -->
      <div class="title-row">
        <div>
          <h1 class="title">공개 요청</h1>
          <p class="subtitle">대화 공개 요청을 보내고 받은 기록이에요.</p>
        </div>
        <button type="button" class="inbox-btn" @click="router.push('/messages')">
          메시지함
          <img :src="iconMessage" alt="" width="24" height="24" />
        </button>
      </div>

      <!-- 보낸/받은 토글 (244:948) -->
      <div class="toggle">
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'sent' }"
          @click="activeTab = 'sent'"
        >
          보낸 요청
        </button>
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'received' }"
          @click="activeTab = 'received'"
        >
          받은 요청<span v-if="hasNewReceived" class="tab-dot" />
        </button>
      </div>

      <!-- ── 보낸 요청 (244:954) ─────────────────── -->
      <div v-if="activeTab === 'sent'" class="list">
        <div v-for="r in sentRequests" :key="r.id" class="card">
          <div class="top-row">
            <ProfileAvatar :size="40" :src="r.imageUrl" />
            <div class="info">
              <p class="name">{{ r.name }}님에게</p>
              <p class="desc">{{ r.desc }}</p>
            </div>
            <span class="badge" :class="r.status">{{ statusLabel[r.status] }}</span>
          </div>
          <p class="date-line">{{ r.dateLine }}</p>

          <!-- 상태별 버튼: 대기중 → 취소 / 승인됨 → 보기 / 거절됨 → 없음 -->
          <button
            v-if="r.status === 'pending'"
            type="button"
            class="btn ghost-violet"
            :disabled="acting"
            @click="cancelRequest(r)"
          >
            요청 취소
          </button>
          <button
            v-else-if="r.status === 'approved'"
            type="button"
            class="btn gradient"
            @click="viewSharedChat(r)"
          >
            공개된 대화 보기
          </button>
        </div>

        <p v-if="loading" class="empty">불러오는 중이에요…</p>
        <p v-else-if="loadError" class="empty">{{ loadError }}</p>
        <p v-else-if="sentRequests.length === 0" class="empty">보낸 요청이 없어요</p>
      </div>

      <!--
        ── 받은 요청 (244:1062) ──────────────────
        카드에는 버튼이 없다. 카드를 누르면 가운데 상자가 뜨고 거기서 수락·거절한다.
        (div 에 role="button" 을 준 이유: 카드 안에 <p>·아바타가 들어가서
         <button> 으로 감싸면 올바른 HTML 이 아니다. 키보드는 아래에서 따로 받는다)
      -->
      <div v-else class="list">
        <div
          v-for="r in receivedRequests"
          :key="r.id"
          class="card clickable"
          role="button"
          tabindex="0"
          :aria-label="`${r.title} 자세히 보기`"
          @click="openRequest(r)"
          @keydown.enter.prevent="openRequest(r)"
          @keydown.space.prevent="openRequest(r)"
        >
          <div class="top-row">
            <ProfileAvatar :size="40" :src="r.imageUrl" />
            <div class="info">
              <p class="name">
                {{ r.title }}
                <!-- 아직 확인 안 한 요청 표시 (244:1073) -->
                <span v-if="r.isNew" class="new-dot" aria-label="새 요청" />
              </p>
              <p class="desc">{{ r.desc }}</p>
            </div>
            <span class="time-ago">{{ r.timeAgo }}</span>
          </div>
          <p class="message">{{ r.message }}</p>
        </div>

        <p v-if="loading" class="empty">불러오는 중이에요…</p>
        <p v-else-if="loadError" class="empty">{{ loadError }}</p>
        <p v-else-if="receivedRequests.length === 0" class="empty">받은 요청이 없어요</p>
      </div>
    </div>

    <!--
      요청 상세 — 뒤 배경을 흐린 채 가운데 뜬다 (BaseModal 이 껍데기를 맡는다)
      받은 요청이면 수락(왼쪽) · 거절(오른쪽)이 대화 위에 붙는다.
      내가 보낸 요청이 승인된 경우에는 이미 정해졌으니 버튼 없이 대화만 보여준다.
    -->
    <BaseModal :open="!!picked" :width="680" @close="closeDetail">
      <template v-if="picked" #head="{ titleId }">
        <div class="detail-head">
          <span class="detail-icon" aria-hidden="true">📨</span>
          <div class="detail-titles">
            <!-- 누가 누구에게 요청한 대화인지 -->
            <h2 :id="titleId" class="detail-title">
              {{ detailFrom }} <span class="arrow">→</span> {{ detailTo }}
            </h2>
            <p class="detail-sub">{{ picked.desc }} · {{ picked.timeAgo ?? picked.dateLine }}</p>
            <p v-if="picked.message" class="detail-note">{{ picked.message }}</p>
          </div>
        </div>
      </template>

      <template v-if="picked">
        <!-- 수락(초록) 왼쪽 · 거절(빨강) 오른쪽 — 받은 요청에서만 -->
        <div v-if="pickedKind === 'received'" class="decide-row">
          <button type="button" class="decide accept" :disabled="acting" @click="approve(picked)">
            수락
          </button>
          <button type="button" class="decide reject" :disabled="acting" @click="decline(picked)">
            거절
          </button>
        </div>

        <!--
          공개하려는 대화 — 메시지함(/messages)의 대화 영역과 같은 말풍선을 쓴다.
          내 쪽은 오른쪽 그라데이션, 상대는 왼쪽 흰 말풍선. 이름은 위, 시각은 아래.
          길어지면 이 안에서만 스크롤된다.
        -->
        <div class="detail-chat">
          <p v-if="messagesLoading" class="detail-loading">대화를 불러오는 중이에요…</p>
          <p v-else-if="!pickedMessages.length" class="detail-loading">
            공개하려는 대화를 불러오지 못했어요.
          </p>

          <div
            v-for="(m, index) in pickedMessages"
            :key="index"
            class="msg-row"
            :class="m.mine ? 'mine' : 'them'"
          >
            <span class="msg-name">{{ m.mine ? mineLabel : themLabel }}</span>
            <div class="bubble" :class="m.mine ? 'mine' : 'them'">{{ m.text }}</div>
            <span class="msg-time">{{ m.time }}</span>
          </div>
        </div>
      </template>
    </BaseModal>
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

/* Figma 244:943 Column (896px, 1.4배) → 640px 로 축소 */
.column {
  display: flex;
  flex-direction: column;
  width: 640px;
  max-width: 100%;
  padding: 28px 24px 40px;
}

.title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.title {
  font-size: 24px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.subtitle {
  margin-top: 4px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
/* 메시지함으로 (244:998 — 사이드바의 공개 요청 버튼과 같은 스타일) */
.inbox-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 30px;
  padding: 8px 10px 8px 16px;
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 8px;
  background: var(--dm-surface-violet-16);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  color: var(--dm-brand-purple);
  white-space: nowrap;
  cursor: pointer;
  transition: filter 0.2s;
}
.inbox-btn:hover {
  filter: brightness(0.97);
}
.inbox-btn img {
  display: block;
}

/* 토글 (244:948 — 채팅 화면과 같은 패턴, 큰 버전) */
.toggle {
  display: flex;
  gap: 4px;
  margin-top: 20px;
  padding: 4px;
  border-radius: 12px;
  background: var(--dm-surface-violet-12);
  border: 1px solid var(--dm-border-violet-30);
}
.tab {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex: 1 0 0;
  min-width: 0;
  height: 38px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  cursor: pointer;
  white-space: nowrap;
}
.tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}
/* 받은 요청 탭의 새 요청 표시 */
.tab-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--dm-brand-coral);
}
.tab.active .tab-dot {
  background: #fff;
}

/* 요청 카드 (244:955 — radius 22.4→16, padding 25.2/22.4→18/16) */
.list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 20px;
}
.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px 18px;
  background: var(--dm-surface-white-60);
  border: 1px solid var(--dm-border-violet-35);
  border-radius: 16px;
}

/*
  받은 요청 카드는 눌러서 상세를 연다.
  마우스를 올리면 살짝 떠오르며 테두리가 진해진다 (다른 화면 카드와 같은 규칙).
*/
.card.clickable {
  cursor: pointer;
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    border-color 0.28s ease,
    background 0.28s ease;
}
.card.clickable:hover,
.card.clickable:focus-visible {
  transform: translateY(-2px) scale(1.01);
  background: var(--dm-white-70);
  border-color: var(--dm-border-violet-50);
  box-shadow: var(--dm-shadow-lift);
  outline: none;
}
.card.clickable:active {
  transform: scale(0.995);
}

@media (prefers-reduced-motion: reduce) {
  .card.clickable {
    transition:
      box-shadow 0.28s ease,
      border-color 0.28s ease,
      background 0.28s ease;
  }
  .card.clickable:hover,
  .card.clickable:focus-visible,
  .card.clickable:active {
    transform: none;
  }
}

.top-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.info {
  flex: 1 0 0;
  min-width: 0;
}
.name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.desc {
  margin-top: 2px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 새 요청 점 (244:1073) */
.new-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--dm-brand-coral);
  flex-shrink: 0;
}

/* 상태 배지 (244:965 — 대기중 보라 / 승인됨 민트 / 거절됨 코랄) */
.badge {
  padding: 5px 10px;
  border-radius: var(--dm-radius-pill);
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
  flex-shrink: 0;
}
.badge.pending {
  background: rgba(184, 166, 232, 0.25);
  border: 1px solid rgba(184, 166, 232, 0.5);
}
.badge.approved {
  background: rgba(153, 229, 199, 0.25);
  border: 1px solid rgba(153, 229, 199, 0.5);
}
.badge.rejected {
  background: rgba(250, 148, 140, 0.25);
  border: 1px solid rgba(250, 148, 140, 0.5);
}

.date-line,
.time-ago {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.time-ago {
  white-space: nowrap;
  flex-shrink: 0;
}

/* 받은 요청 설명 문구 (244:1076) */
.message {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-heading);
}

/* 버튼 (244:968 — h 50.4→36, radius 14→10) */
.btn {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 36px;
  width: 100%;
  border: none;
  border-radius: 10px;
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  transition: filter 0.2s;
}
.btn:hover {
  filter: brightness(1.03);
}
.btn.gradient {
  background: var(--dm-gradient-brand);
  color: #fff;
}
.btn.ghost-violet {
  background: var(--dm-surface-violet-14);
  border: 1px solid var(--dm-border-violet-40);
  color: var(--dm-brand-purple);
}
.btn.ghost {
  background: var(--dm-surface-white-50);
  border: 1px solid var(--dm-border-violet-40);
  color: var(--dm-text-muted);
}

/*
  ── 받은 요청 상세 상자 ───────────────────────
  공개 대화 상세(8-4 PublicConvoDetail)와 같은 형식이다.
    머리(아이콘 + 누가 누구에게) → 수락·거절 → 대화
*/
.detail-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  min-width: 0;
}
/* 공개 대화 카드의 아이콘 원과 같은 규격 (40px) */
.detail-icon {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: var(--dm-surface-violet-18);
  font-size: 18px;
  line-height: 1;
}
.detail-titles {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.detail-title {
  font-size: 18px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
/* 요청 방향 화살표는 이름보다 연하게 */
.detail-title .arrow {
  margin: 0 2px;
  color: var(--dm-text-muted);
}
.detail-sub {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.detail-note {
  font-size: 13px;
  line-height: 19px;
  color: var(--dm-text-heading);
}

/* 수락은 왼쪽, 거절은 오른쪽 (내용을 읽기 전에 눈에 들어오도록 위에 둔다) */
.decide-row {
  display: flex;
  gap: 8px;
}
.decide {
  flex: 1 0 0;
  min-width: 0;
  height: 40px;
  border-radius: 10px;
  font-family: inherit;
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  cursor: pointer;
  transition:
    background 0.2s ease,
    transform 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.decide:active {
  transform: scale(0.98);
}
/* 처리 중에는 두 번 눌리지 않게 잠근다 */
.decide:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.decide:disabled:active {
  transform: none;
}

/*
  수락 = 초록 / 거절 = 빨강.
  꽉 찬 색은 너무 진해서, 보낸 요청 탭의 "승인됨 · 거절됨" 배지와 같은
  연한 파스텔(배경 25% + 보더 50%)을 쓴다. 글자만 진하게 둬서 읽힌다.
*/
.decide.accept {
  background: rgba(153, 229, 199, 0.25);
  border: 1px solid rgba(153, 229, 199, 0.5);
  color: var(--dm-spring-green-40);
}
.decide.reject {
  background: rgba(250, 148, 140, 0.25);
  border: 1px solid rgba(250, 148, 140, 0.5);
  color: var(--dm-red-62);
}

/* 연한 색이라 밝기 조절로는 변화가 안 보인다 — 배경을 조금 더 진하게 */
.decide.accept:hover {
  background: rgba(153, 229, 199, 0.42);
}
.decide.reject:hover {
  background: rgba(250, 148, 140, 0.42);
}

/*
  공개하려는 대화 — 길어지면 이 안에서만 스크롤된다.
  말풍선 규격은 메시지함(ChatInboxView)과 같게 맞췄다.
  다만 상자가 좁으니 아바타는 두지 않고 이름만 위에 붙인다.
*/
.detail-chat {
  display: flex;
  flex-direction: column;
  gap: 14px;
  /* 상자가 넓어졌으니 대화도 조금 더 보여준다 */
  max-height: 340px;
  overflow-y: auto;
  padding: 16px;
  border-radius: 12px;
  background: var(--dm-surface-violet-8);
}
/* 대화를 받아오는 중 · 못 받았을 때 */
.detail-loading {
  font-size: 13px;
  line-height: 1.6;
  color: var(--dm-text-muted);
  text-align: center;
}

.msg-row {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
/* 내 쪽은 오른쪽, 상대는 왼쪽 (이름·시각도 같은 쪽으로 붙는다) */
.msg-row.mine {
  align-items: flex-end;
}
.msg-row.them {
  align-items: flex-start;
}

.msg-name {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.msg-time {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
}

/* 메시지함과 같은 말풍선 (글자 15px, 패딩 10/16, 한쪽 모서리만 각지게) */
.bubble {
  max-width: 84%;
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

@media (prefers-reduced-motion: reduce) {
  .decide {
    transition: filter 0.2s ease;
  }
  .decide:active {
    transform: none;
  }
}

.empty {
  padding: 32px;
  font-size: 13px;
  color: var(--dm-text-muted);
  text-align: center;
}

@media (max-width: 700px) {
  .column {
    padding: 24px 16px 32px;
  }
}
</style>
