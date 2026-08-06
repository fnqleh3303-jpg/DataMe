<!--
  ChatInboxView = 메시지함 페이지 ('/messages')
  Figma: 240:838 "7-1. 메시지함 (받은 대화 · 통합 화면)"

  - 받은 대화: 다른 사람이 내 AI 와 나눈 대화 — 보기 전용 (하단 입력 비활성)
  - 보낸 대화: 내가 다른 사람의 AI 와 나눈 대화 — 메시지 전송 가능
  나 자신과 대화 화면(ChatSelfView)과 같은 요소를 재사용한다:
  카톡식 메타(프사·이름·시간), 입력중 표시(점 3개 + 둠칫 프사), 자동 스크롤.

  백엔드 연결 (api/personaChat.js — 친구 AI 대화)
    · 목록 — GET /persona-chats?type=receive(받은) | send(보낸)
    · 상세 — GET /persona-chats/{id}
    · 질문 — POST /persona-chats/{id}/messages (SSE 스트리밍)
  보낼 수 있는지는 탭이 아니라 서버가 준 viewerRole 로 판단한다.
  (visitor = 내가 찾아간 대화만 질문할 수 있다)
-->
<script setup>
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import InboxSidebar from '@/components/chat/InboxSidebar.vue'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'
import ConfirmModal from '@/components/common/ConfirmModal.vue'
import * as personaApi from '@/api/personaChat'
import { useToastStore } from '@/stores/toast'
import { withParticle } from '@/utils/korean'

const route = useRoute()
const router = useRouter()
const toast = useToastStore()

// 화면 탭 ↔ 서버 조회 방향
//   받은 대화 = receive (내가 페르소나 주인) / 보낸 대화 = send (내가 방문자)
const TAB_TYPE = { received: 'receive', sent: 'send' }

// ── 화면 상태
const activeTab = ref(route.query.tab === 'sent' ? 'sent' : 'received')
const receivedChats = ref([])
const sentChats = ref([])
const chats = computed(() =>
  activeTab.value === 'received' ? receivedChats.value : sentChats.value,
)

const selectedId = ref(null)
// 열려 있는 대화 상세 (목록 행이 아니라 서버에서 받아온 대화 본문)
const current = ref(null)
const draft = ref('')
let nextLocalId = 1 // 서버 id 가 아직 없는 화면용 메시지 id

const listLoading = ref(false)

/*
  질문을 보낼 수 있는지는 탭이 아니라 서버가 준 viewerRole 로 판단한다.
  visitor(내가 찾아간 대화)만 보낼 수 있고, owner(내 AI 가 답한 대화)는 보기 전용.
*/
const isReadOnly = computed(() => (current.value ? current.value.viewerRole !== 'visitor' : true))

/*
  머리글의 프사·이름을 누르면 그 사람의 공개 프로필(8-2)로 간다.

  ⚠️ 익명으로 찾아온 방문자는 링크를 걸지 않는다. 누구인지 밝히지 않기로
     하고 들어온 사람이라 서버도 userId 를 주지 않는다.
     (공개 요청을 보낼 때 실명을 못 고르게 막는 것과 같은 이유다)
*/
const partnerTo = computed(() => {
  const chat = current.value
  if (!chat || chat.anonymous || !chat.partnerId) return null
  return `/friends/${chat.partnerId}`
})

// 왼쪽(상대) 말풍선에 붙는 이름: 받은 대화 = 사람, 보낸 대화 = 그 사람의 AI
const themName = computed(() =>
  current.value ? (isReadOnly.value ? current.value.name : `${current.value.name}의 AI`) : '',
)

// 상대 AI 입력중 표시 (첫 답변 조각이 오기 전까지)
const aiTyping = ref(false)
// 스트리밍(질문 전송~답변 완료) 중인지 — 겹쳐 보내지 않게 잠근다
const streaming = ref(false)

// 화면을 떠나면 진행 중이던 스트림을 끊는다
let aborter = null

// ── 자동 스크롤 ──────────────────────────────
const chatWrapEl = ref(null)

// 스크롤이 맨 아래에 붙어 있는지 (조금 여유를 둔다)
function isAtBottom() {
  const el = chatWrapEl.value
  // 아직 안 그려졌으면 새로 여는 것이니 아래로 본다
  if (!el) return true
  return el.scrollHeight - el.scrollTop - el.clientHeight < 80
}

// 마지막으로 아래까지 따라간 대화 — 대화를 갈아끼우면 무조건 아래에서 시작한다
let scrolledChatId = null

/*
  새 말풍선이 생기면 아래로 따라간다.

  ⚠️ 위쪽 기록을 읽고 있는 중에는 끌어내리지 않는다. 새 메시지가 뒤에서
     도착할 수 있게 되면서(아래 따라잡기) 읽던 자리를 잃는 일이 생긴다.
     내가 보낸 직후에는 이미 맨 아래에 있으므로 이 규칙으로도 그대로 따라간다.

  watch 는 DOM 이 바뀌기 전에 돌기 때문에, 여기서 읽는 위치는 "새 말풍선이
  붙기 전" 위치다. 그래서 판단이 맞다.
*/
watch([() => current.value?.messages.length, aiTyping], async () => {
  const changedChat = selectedId.value !== scrolledChatId
  const follow = changedChat || isAtBottom()

  await nextTick()
  scrolledChatId = selectedId.value
  if (!follow || !chatWrapEl.value) return

  chatWrapEl.value.scrollTo({
    top: chatWrapEl.value.scrollHeight,
    // 대화를 새로 열 때 긴 기록을 훑으며 내려가면 어지럽다
    behavior: changedChat ? 'auto' : 'smooth',
  })
})

// ── 시간 표기 ────────────────────────────────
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

// 사이드바용 '방금 / n분 전 / 어제 / 7월 20일'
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

// ── 서버 응답 → 화면 모양 ────────────────────
function toRow(summary) {
  return {
    id: summary.personaChatId,
    // 익명 방문자면 서버가 닉네임을 '익명'으로 준다
    name: summary.partner?.nickname || '익명',
    imageUrl: summary.partner?.userImageUrl || '',
    /*
      ⚠️ 목록 응답에 안 읽은 메시지 수가 없어서 0 으로 둔다.
         (백엔드에 필드가 생기면 여기만 채우면 사이드바 배지가 살아난다)
    */
    unread: 0,
    lastAt: formatRelative(new Date(summary.createdAt)),
    anonymous: !!summary.isAnonymous,
  }
}

/*
  방문자 메시지(user)는 찾아간 사람 쪽, AI 답변(ai)은 페르소나 주인 쪽에 붙는다.
    · 내가 방문자면 → user = 나(mine),   ai = 상대의 AI(them)
    · 내가 주인이면 → user = 방문자(them), ai = 내 AI(mine)
*/
function toMessage(dto, iAmVisitor) {
  const date = new Date(dto.createdAt) // epoch ms
  const fromVisitor = dto.role === 'user'
  return {
    id: dto.messageId,
    from: fromVisitor === iAmVisitor ? 'mine' : 'them',
    text: dto.content,
    time: formatTime(date),
    date: formatDate(date),
  }
}

function toDetail(dto) {
  const iAmVisitor = dto.viewerRole === 'visitor'
  return {
    id: dto.personaChatId,
    name: dto.partner?.nickname || '익명',
    imageUrl: dto.partner?.userImageUrl || '',
    // 공개 요청을 보낼 때 승인자로 쓴다 (익명 방문자면 없다)
    partnerId: dto.partner?.userId ?? null,
    viewerRole: dto.viewerRole,
    anonymous: !!dto.isAnonymous,
    messages: (dto.messages ?? []).map((m) => toMessage(m, iAmVisitor)),
  }
}

// ── 목록·상세 불러오기 ───────────────────────
/**
 * @param {string} tab 'received' | 'sent'
 * @param {boolean} [quiet] 뒤에서 따라잡는 조회인지.
 *   true 면 "불러오는 중" 표시도, 실패 안내도 내지 않는다.
 *   (몇 초마다 도는 조회라 그때마다 알리면 화면이 시끄럽다)
 */
async function loadList(tab, quiet = false) {
  const target = tab === 'received' ? receivedChats : sentChats
  if (!quiet) listLoading.value = true
  try {
    const { items } = await personaApi.getChats(TAB_TYPE[tab])
    // 기다리는 동안 탭을 옮겼으면 받아온 값을 버린다
    if (quiet && activeTab.value !== tab) return
    target.value = items.map(toRow)
  } catch (error) {
    if (quiet) return // 조용히 넘기고 다음 차례에 다시 받는다
    target.value = []
    if (error.status !== 401) toast.show(error.message)
  } finally {
    if (!quiet) listLoading.value = false
  }
}

async function openChat(chat) {
  if (streaming.value) return // 답변을 받는 중에는 대화를 갈아끼우지 않는다
  selectedId.value = chat.id
  try {
    current.value = toDetail(await personaApi.getChat(chat.id))
    if ('unread' in chat) chat.unread = 0 // 읽음 처리 (표시용)
  } catch (error) {
    current.value = null
    toast.show(error.status === 404 ? '대화를 찾을 수 없어요' : error.message)
  }
}

async function changeTab(tab) {
  if (streaming.value) aborter?.abort()
  activeTab.value = tab
  current.value = null
  selectedId.value = null
  if (chats.value.length === 0) await loadList(tab)
  // 탭의 첫 대화를 자동으로 연다
  if (chats.value[0]) openChat(chats.value[0])
}

onMounted(async () => {
  await loadList(activeTab.value)

  /*
    친구 프로필에서 대화를 시작하고 들어온 경우 (?tab=sent&chat=12).
    방금 만든 대화가 목록에 아직 안 실려 있을 수 있어, 목록에 없으면
    그 id 로 바로 상세를 연다. (목록은 다음 조회에서 맞춰진다)
  */
  const wanted = Number(route.query.chat)
  if (wanted) {
    openChat(chats.value.find((c) => c.id === wanted) ?? { id: wanted })
    return
  }
  if (chats.value[0]) openChat(chats.value[0])
})

/*
  ── 새 메시지 따라잡기 ───────────────────────
  ⚠️ 서버에는 "새 메시지가 왔다"고 알려주는 통로가 없다. SSE 는 내가 보낸
     질문의 답변을 흘려보낼 때만 열리고 끝나면 닫힌다. 그래서 열려 있는
     대화와 목록을 주기적으로 다시 물어 따라잡는다.

  이게 없으면 새로고침할 때까지 안 보이는 것들:
    · 받은 대화 — 남이 내 AI 와 이야기하는 중이라 내가 아무것도 안 해도 늘어난다
    · 보낸 대화 — 다른 창·다른 기기에서 이어 나눈 대화
    · 목록 — 방금 새로 생긴 대화

  화면이 보이지 않는 동안에는 쉬고, 다시 보이면 기다리지 않고 한 번 받아온다.
  (탭을 오래 켜 두고 돌아왔을 때 6초를 더 기다리지 않게)
*/
const POLL_MS = 6000
let pollTimer = null
// 앞 조회가 아직 안 끝났으면 겹쳐 보내지 않는다
let polling = false

async function refreshOpenChat() {
  const id = selectedId.value
  if (!id || !current.value) return

  let detail
  try {
    detail = toDetail(await personaApi.getChat(id))
  } catch {
    return // 조용히 넘긴다 (다음 차례에 다시 받는다)
  }

  // 기다리는 동안 다른 대화로 옮겼거나 닫았으면 버린다
  if (selectedId.value !== id || !current.value) return

  /*
    서버 쪽에 더 있을 때만 갈아끼운다. 같으면 그대로 두어야 스크롤 위치와
    화면 상태를 건드리지 않는다.

    ⚠️ 화면에는 아직 서버에 없는 임시 말풍선(local-N)이 섞여 있을 수 있어
       (스트리밍이 실패한 경우 등) 개수를 그냥 비교하면 안 된다.
       서버에서 온 것만 세서 비교한다.
  */
  const shownFromServer = current.value.messages.filter(
    (msg) => !String(msg.id).startsWith('local-'),
  ).length
  if (detail.messages.length <= shownFromServer) return

  current.value = detail
}

async function catchUp() {
  /*
    답변을 받는 중에는 건드리지 않는다. 스트리밍으로 한 글자씩 자라는
    말풍선을 서버 응답으로 덮어쓰면 글자가 사라지거나 되돌아간다.
  */
  if (polling || streaming.value || document.visibilityState !== 'visible') return

  polling = true
  try {
    await Promise.all([refreshOpenChat(), loadList(activeTab.value, true)])
  } finally {
    polling = false
  }
}

function startCatchUp() {
  stopCatchUp()
  pollTimer = setInterval(catchUp, POLL_MS)
}

function stopCatchUp() {
  if (pollTimer) clearInterval(pollTimer)
  pollTimer = null
}

function onVisibilityChange() {
  if (document.visibilityState === 'visible') {
    catchUp()
    startCatchUp()
  } else {
    stopCatchUp()
  }
}

onMounted(() => {
  document.addEventListener('visibilitychange', onVisibilityChange)
  startCatchUp()
})

onUnmounted(() => {
  document.removeEventListener('visibilitychange', onVisibilityChange)
  stopCatchUp()
  // 진행 중이던 스트림도 끊는다
  aborter?.abort()
})

// ── 질문 전송 (SSE 스트리밍) ─────────────────
async function send() {
  const text = draft.value.trim()
  if (!text || isReadOnly.value || !current.value || streaming.value) return
  draft.value = ''

  const chat = current.value
  chat.messages.push({
    id: `local-${nextLocalId++}`,
    from: 'mine',
    text,
    time: formatTime(),
    date: formatDate(),
  })

  streaming.value = true
  aiTyping.value = true
  aborter = new AbortController()

  // 답변 조각이 오기 시작하면 이 말풍선의 글자가 자라난다
  let aiMessage = null

  try {
    await personaApi.streamQuestion({
      personaChatId: chat.id,
      question: text,
      signal: aborter.signal,
      onToken(token) {
        if (!token) return
        if (!aiMessage) {
          aiTyping.value = false
          chat.messages.push({
            id: `local-${nextLocalId++}`,
            from: 'them',
            text: '',
            time: formatTime(),
            date: formatDate(),
          })
          // push 한 원본이 아니라 배열이 감싼 반응형 프록시를 잡아야 글자가 실시간으로 그려진다
          aiMessage = chat.messages[chat.messages.length - 1]
        }
        aiMessage.text += token
        chatWrapEl.value?.scrollTo({ top: chatWrapEl.value.scrollHeight })
      },
      /*
        done 은 답변 전문과 저장된 messageId 를 함께 준다.
        조각을 하나도 못 받은 경우에도 답변이 사라지지 않게 여기서 채운다.
      */
      onDone({ content, messageId }) {
        if (!content && !aiMessage) return
        if (!aiMessage) {
          aiTyping.value = false
          chat.messages.push({
            id: `local-${nextLocalId++}`,
            from: 'them',
            text: '',
            time: formatTime(),
            date: formatDate(),
          })
          aiMessage = chat.messages[chat.messages.length - 1]
        }
        if (content) aiMessage.text = content
        if (messageId) aiMessage.id = messageId
      },
    })
  } catch (error) {
    if (error.name !== 'AbortError') {
      toast.show(sendErrorMessage(error))
      // 답변이 시작되지 못했으면 입력한 질문을 돌려준다 (다시 보내기 쉽게)
      if (!aiMessage) draft.value = text
    }
  } finally {
    streaming.value = false
    aiTyping.value = false
    /*
      스트리밍으로 그린 말풍선은 화면용 임시 id(local-N)를 갖고 있다.
      끝난 직후 한 번 따라잡아 서버가 매긴 id 로 맞춰 둔다.
      (그래야 위 refreshOpenChat 의 "서버에서 온 것만 세기" 가 어긋나지 않는다)
    */
    catchUp()
  }
}

// 서버가 알려주는 실패 이유를 사람 말로 (명세의 403 / 409 / 422)
function sendErrorMessage(error) {
  if (error.status === 403) return '상대가 프로필 공개를 내려서 더 이상 대화할 수 없어요'
  if (error.status === 409) return '앞 질문의 답변을 만들고 있어요. 잠시 뒤에 보내주세요'
  if (error.status === 422) return '상대의 분석이 아직 끝나지 않아 대화할 수 없어요'
  if (error.status === 401) return '로그인이 필요해요'
  return error.message
}

// 사이드바 "공개 요청" → 공개 요청 목록 페이지로
function goShareRequests() {
  router.push('/share-requests')
}

/*
  공개 요청하기 — 어느 대화의 어떤 구간을 공개할지 고르는 화면으로 보낸다.

  승인자는 넘기지 않는다. 서버가 대화의 주인·방문자 중 내가 아닌 쪽을 승인자로
  잡으므로, userId 를 알 수 없는 익명 방문자와의 대화도 요청할 수 있다.
  다만 상대를 드러낼 수 없으니 실명 공개를 못 고르게 익명으로 고정해서 넘긴다.
*/
function requestShare() {
  if (!current.value) return

  const anonymousOnly = current.value.anonymous || !current.value.partnerId

  router.push({
    path: '/share-request',
    query: {
      chat: current.value.id,
      friend: current.value.name,
      ...(anonymousOnly ? { anonymous: '1' } : {}),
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
/*
  나가기 — DELETE /persona-chats/{id}

  대화가 지워지는 게 아니라 내 쪽에서만 안 보이게 된다 (상대는 그대로 본다).
  목록 조회가 안 보이는 대화를 걸러내므로(isOwnerVisiable / isVistorVisible)
  한 번 나가면 되돌릴 방법이 없다. 그래서 먼저 물어본다.
*/
const leaveTarget = ref(null)

// 확인창 문구 — 익명에는 "님" 을 붙이지 않는다 ("익명 님" 은 어색하다)
const leaveWho = computed(() => {
  const name = leaveTarget.value?.name
  return !name || name === '익명' ? '익명 방문자' : `${name} 님`
})

function leaveChat(chat) {
  leaveTarget.value = chat
}

// 기다리게 하지 않으려고 먼저 목록에서 지우고 API 를 보내고, 실패하면 되돌린다
async function confirmLeave() {
  const chat = leaveTarget.value
  leaveTarget.value = null
  if (!chat) return

  const list = activeTab.value === 'received' ? receivedChats : sentChats
  const kept = list.value
  const wasOpen = selectedId.value === chat.id

  list.value = kept.filter((c) => c.id !== chat.id)
  if (wasOpen) {
    if (streaming.value) aborter?.abort()
    current.value = null
    selectedId.value = null
    if (chats.value[0]) openChat(chats.value[0])
  }

  try {
    await personaApi.leaveChat(chat.id)
  } catch (error) {
    // 되돌린다 (원래 순서 그대로)
    list.value = kept
    if (wasOpen) openChat(chat)
    toast.show(error.status === 404 ? '이미 나간 대화예요' : '대화를 나가지 못했어요')
  }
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
        <!--
          프사·이름을 누르면 그 사람의 공개 프로필로 간다.
          익명 방문자는 갈 곳이 없어 링크가 아닌 평범한 상자로 그린다.
        -->
        <component
          :is="partnerTo ? RouterLink : 'div'"
          :to="partnerTo ?? undefined"
          class="p-who"
          :class="{ linked: !!partnerTo }"
          :aria-label="partnerTo ? `${current.name} 공개 프로필 보기` : undefined"
        >
          <ProfileAvatar :size="44" :src="current.imageUrl" />
          <div class="p-title">
            <p class="p-name">{{ current.name }}</p>
            <p class="p-sub">
              {{ isReadOnly ? '내 디지털 AI와의 대화' : `${current.name}님의 AI와의 대화` }}
            </p>
          </div>
        </component>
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
              <ProfileAvatar :size="40" :src="current.imageUrl" />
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
              <ProfileAvatar :size="40" :src="current.imageUrl" />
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
            maxlength="2000"
            :placeholder="`${current.name}님의 AI에게 말을 걸어보세요`"
          />
          <button type="submit" class="send" :disabled="streaming">
            {{ streaming ? '전송 중…' : '전송' }}
          </button>
        </form>
      </div>
    </div>

    <!-- 선택된 대화가 없을 때 -->
    <div v-else class="detail empty-detail">
      <p v-if="listLoading">대화를 불러오는 중이에요…</p>
      <p v-else-if="chats.length === 0">
        {{
          activeTab === 'received'
            ? '아직 내 AI 와 대화한 사람이 없어요'
            : '아직 친구의 AI 와 나눈 대화가 없어요'
        }}
      </p>
      <p v-else>왼쪽에서 대화를 선택해 주세요</p>
    </div>

    <!-- 나가기 확인 — 한 번 나가면 내 목록에서 되돌릴 수 없다 -->
    <ConfirmModal
      :open="!!leaveTarget"
      title="이 대화를 나갈까요?"
      :message="`${leaveWho}${withParticle(leaveWho)}의 대화가 내 목록에서 사라져요.`"
      note="상대에게는 그대로 남아 있고, 나간 대화는 다시 볼 수 없어요."
      confirm-label="나가기"
      danger
      @confirm="confirmLeave"
      @cancel="leaveTarget = null"
    />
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
/*
  프사 + 이름 묶음. 원래 .p-head 가 직접 들고 있던 두 요소를 감싼 것이라
  같은 gap 을 그대로 쓴다 (머리글 배치는 바뀌지 않는다).
*/
.p-who {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  text-decoration: none;
}
/* 누를 수 있을 때만 손가락 커서와 강조 (익명 방문자는 링크가 없다) */
.p-who.linked {
  cursor: pointer;
  border-radius: 12px;
  transition: background 0.2s ease;
}
.p-who.linked:hover {
  background: var(--dm-surface-violet-12);
}
.p-who.linked:hover .p-name {
  color: var(--dm-brand-purple);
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
  transition: color 0.2s ease;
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
/* 답변을 받는 중에는 겹쳐 보낼 수 없다 */
.send:disabled {
  opacity: 0.55;
  cursor: not-allowed;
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
