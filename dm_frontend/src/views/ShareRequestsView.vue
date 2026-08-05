<!--
  ShareRequestsView = 공개 요청 페이지 ('/share-requests')
  Figma: 244:896 (7-3. 보낸 목록) / 244:1004 (7-5. 받은 목록) — 같은 화면의 두 탭

  메시지함 사이드바의 "공개 요청" 버튼으로 들어온다.
  - 보낸 요청: 내가 남에게 보낸 대화 공개 요청 (대기중/승인됨/거절됨 + 취소·보기)
  - 받은 요청: 남이 나에게 보낸 요청 (승인/거절)

  ⚠️ 시안(1.4배 스케일)을 채팅 화면과 같은 기준으로 축소해서 구현했다.
  데이터는 아직 백엔드가 없어서 시안 속 더미다.
-->
<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'
import BaseModal from '@/components/common/BaseModal.vue'
import iconMessage from '@/assets/icons/message.svg'

const route = useRoute()
const router = useRouter()

// ── 더미 데이터 (API 연결 시 교체)
// 보낸 요청: status = 'pending' | 'approved' | 'rejected'
const sentRequests = ref([
  {
    id: 1,
    name: '김민서',
    desc: '익명으로 30+개의 메시지 공개 요청',
    status: 'pending',
    dateLine: '7월 20일에 요청',
  },
  {
    id: 2,
    name: '이순신',
    desc: '7/18 ~ 7/20 대화 공개 요청',
    status: 'approved',
    dateLine: '7월 18일에 요청 · 7월 19일 승인됨',
    message: '이순신님이 공개를 승인했어요. 아래 대화가 공개돼 있어요.',
    /*
      공개된 대화 (승인된 요청만 볼 수 있다) — ⚠️ 더미
      내가 보낸 요청이므로 "나" 와 "상대의 AI" 가 나눈 대화다.
    */
    messages: [
      { mine: true, text: '요즘 고민이 하나 있는데 물어봐도 될까요?', time: '19:40' },
      { mine: false, text: '네, 편하게 말해보세요.', time: '19:41' },
      { mine: true, text: '결정을 자꾸 미루는 편인데 이유를 잘 모르겠어요.', time: '19:43' },
      { mine: false, text: '고르고 나서 후회할까 봐 미루는 경우가 많아요.', time: '19:45' },
      { mine: true, text: '맞아요. 그 말이 정확한 것 같네요.', time: '19:47' },
      { mine: false, text: '작은 것부터 정해보면 조금씩 편해져요.', time: '19:48' },
    ],
  },
  {
    id: 3,
    name: '박지수',
    desc: '20+개의 메시지 공개 요청',
    status: 'rejected',
    dateLine: '7월 15일에 요청 · 7월 16일 거절됨',
  },
])

// 받은 요청: isNew = 아직 확인 안 한 요청 (이름 옆 점)
const receivedRequests = ref([
  {
    id: 11,
    name: '최유진',
    title: '최유진님의 요청',
    desc: '메시지 5개 공개 요청',
    timeAgo: '32분 전 요청',
    message: '최유진님이 나의 디지털 AI와 나눈 대화를 공개하고 싶어해요.',
    // 공개하려는 대화 (상세 상자에서 읽고 판단한다) — ⚠️ 더미
    messages: [
      { mine: false, text: '요즘 어떻게 지내? 연락 못 한 지 오래됐네.', time: '10:12' },
      { mine: true, text: '잘 지내요. 요즘은 일이 좀 몰려서 정신없었어요.', time: '10:20' },
      { mine: false, text: '그럴 때 있지. 무리하지 말고.', time: '10:21' },
      { mine: true, text: '고마워요. 그렇게 말해주니 좀 낫네요.', time: '10:22' },
      { mine: false, text: '조만간 얼굴 보자. 밥은 내가 살게.', time: '10:24' },
      { mine: true, text: '좋아요. 다음 주 편한 날 알려줘요.', time: '10:25' },
    ],
    isNew: true,
  },
  {
    id: 12,
    name: '익명',
    title: '익명의 요청',
    desc: '7/12 ~ 7/14 대화 공개 요청',
    timeAgo: '3시간 전 요청',
    message: '누군가가 대화 내용만 공개하고 싶어해요.',
    messages: [
      { mine: false, text: '이거 물어봐도 되나 싶어서 계속 망설였어요.', time: '21:02' },
      { mine: true, text: '괜찮아요. 편하게 물어보세요.', time: '21:03' },
      {
        mine: false,
        text: '사람들한테 먼저 말 붙이는 게 원래 그렇게 어려운 건가요?',
        time: '21:05',
      },
      { mine: true, text: '어려운 사람도 많아요. 저도 먼저 꺼내는 편은 아니에요.', time: '21:06' },
      { mine: false, text: '그렇게 말해주니까 좀 마음이 놓이네요.', time: '21:08' },
      { mine: true, text: '천천히 해도 돼요. 급할 것 없어요.', time: '21:09' },
      { mine: false, text: '고마워요. 오늘 대화 기억해둘게요.', time: '21:11' },
    ],
    isNew: true,
  },
  {
    id: 13,
    name: '오세훈',
    title: '오세훈님의 요청',
    desc: '메시지 3개 공개 요청',
    timeAgo: '어제 요청',
    message: '실명으로 표시하고 대화를 공개하고 싶어해요.',
    messages: [
      { mine: false, text: '어제 그 얘기 다시 생각해봤는데 네 말이 맞았어.', time: '09:31' },
      { mine: true, text: '그렇게 말해줘서 고마워요.', time: '09:34' },
      { mine: false, text: '이 대화 남겨두고 싶어서 공개 요청 보냈어.', time: '09:36' },
    ],
    isNew: false,
  },
])

const activeTab = ref('sent') // 'sent' | 'received'

// 공개 요청 보내기 화면에서 방금 보낸 요청 (?newTo=이름&newDesc=내용)
// 목록 맨 위에 대기중 카드로 쌓아 보낸 게 바로 보이게 한다 (API 연결 시 교체)
if (route.query.newTo) {
  sentRequests.value.unshift({
    id: Date.now(),
    name: String(route.query.newTo),
    desc: String(route.query.newDesc ?? '대화 공개 요청'),
    status: 'pending',
    dateLine: '방금 요청',
  })
  activeTab.value = 'sent'
}

const statusLabel = { pending: '대기중', approved: '승인됨', rejected: '거절됨' }

// 받은 요청 탭에 새 요청이 있으면 토글에 표시해줄 수도 있게 계산해 둔다
const hasNewReceived = computed(() => receivedRequests.value.some((r) => r.isNew))

function cancelRequest(req) {
  // 보낸 요청 취소 → 목록에서 제거
  sentRequests.value = sentRequests.value.filter((r) => r.id !== req.id)
  // TODO: 요청 취소 API 연결
}

/*
  승인된 내 요청의 "공개된 대화 보기" — 받은 요청과 같은 상자를 띄운다.
  이미 승인이 끝났으니 수락·거절 버튼은 넣지 않는다.
*/
function viewSharedChat(req) {
  picked.value = req
  pickedKind.value = 'sent'
}

/*
  ── 받은 요청 상세 ───────────────────────────
  목록 카드에는 버튼을 두지 않고, 카드를 누르면 가운데 상자가 뜬다.
  수락 · 거절은 그 상자 위쪽에서 한다. (내용을 읽고 나서 고르게 하려고)
*/
const picked = ref(null)
/*
  같은 상자를 두 곳에서 쓴다.
    'received' — 남이 나에게 보낸 요청. 읽고 나서 수락·거절한다
    'sent'     — 내가 보낸 요청이 승인된 경우. 공개된 대화만 본다 (버튼 없음)
*/
const pickedKind = ref('received')

// 이름 표시 — 익명에는 "님"을 붙이지 않는다 ("익명님" 은 어색하다)
function withHonorific(name) {
  if (!name) return ''
  return name === '익명' ? name : `${name}님`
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

function openRequest(req) {
  picked.value = req
  pickedKind.value = 'received'
  // 열어봤으면 "새 요청" 표시를 지운다
  req.isNew = false
}

function approve(req) {
  receivedRequests.value = receivedRequests.value.filter((r) => r.id !== req.id)
  picked.value = null
  // TODO: 승인 API 연결
}

function decline(req) {
  receivedRequests.value = receivedRequests.value.filter((r) => r.id !== req.id)
  picked.value = null
  // TODO: 거절 API 연결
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

        <p v-if="sentRequests.length === 0" class="empty">보낸 요청이 없어요</p>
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

        <p v-if="receivedRequests.length === 0" class="empty">받은 요청이 없어요</p>
      </div>
    </div>

    <!--
      요청 상세 — 뒤 배경을 흐린 채 가운데 뜬다 (BaseModal 이 껍데기를 맡는다)
      받은 요청이면 수락(왼쪽) · 거절(오른쪽)이 대화 위에 붙는다.
      내가 보낸 요청이 승인된 경우에는 이미 정해졌으니 버튼 없이 대화만 보여준다.
    -->
    <BaseModal :open="!!picked" :width="680" @close="picked = null">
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
          <button type="button" class="decide accept" @click="approve(picked)">수락</button>
          <button type="button" class="decide reject" @click="decline(picked)">거절</button>
        </div>

        <!--
          공개하려는 대화 — 메시지함(/messages)의 대화 영역과 같은 말풍선을 쓴다.
          내 쪽은 오른쪽 그라데이션, 상대는 왼쪽 흰 말풍선. 이름은 위, 시각은 아래.
          길어지면 이 안에서만 스크롤된다.
        -->
        <div class="detail-chat">
          <div
            v-for="(m, index) in picked.messages ?? []"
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
