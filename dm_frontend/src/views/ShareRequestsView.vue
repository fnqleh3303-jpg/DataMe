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
    isNew: true,
  },
  {
    id: 12,
    name: '익명',
    title: '익명의 요청',
    desc: '7/12 ~ 7/14 대화 공개 요청',
    timeAgo: '3시간 전 요청',
    message: '누군가가 대화 내용만 공개하고 싶어해요.',
    isNew: true,
  },
  {
    id: 13,
    name: '오세훈',
    title: '오세훈님의 요청',
    desc: '메시지 3개 공개 요청',
    timeAgo: '어제 요청',
    message: '실명으로 표시하고 대화를 공개하고 싶어해요.',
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

function viewSharedChat() {
  // TODO: 공개된 대화 보기 — 공개 대화 화면이 생기면 라우팅 연결
}

function approve(req) {
  receivedRequests.value = receivedRequests.value.filter((r) => r.id !== req.id)
  // TODO: 승인 API 연결
}

function decline(req) {
  receivedRequests.value = receivedRequests.value.filter((r) => r.id !== req.id)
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
            <ProfileAvatar :size="40" :initial="r.name[0]" />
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

      <!-- ── 받은 요청 (244:1062) ────────────────── -->
      <div v-else class="list">
        <div v-for="r in receivedRequests" :key="r.id" class="card">
          <div class="top-row">
            <ProfileAvatar :size="40" :initial="r.name[0]" />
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
          <div class="btn-row">
            <button type="button" class="btn gradient half" @click="approve(r)">승인</button>
            <button type="button" class="btn ghost half" @click="decline(r)">거절</button>
          </div>
        </div>

        <p v-if="receivedRequests.length === 0" class="empty">받은 요청이 없어요</p>
      </div>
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

.btn-row {
  display: flex;
  gap: 8px;
}
.btn.half {
  flex: 1 0 0;
  min-width: 0;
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
