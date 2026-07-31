<!--
  ShareRequestSendView = 공개 요청 보내기 페이지 ('/share-request')
  Figma: 245:928 (7-4. 메시지 선택) / 245:1082 (7-6. 기간 선택)

  메시지함 상세 헤더의 "공개 요청하기"로 들어온다. (?friend=이름)
  재밌었던 대화 구간을 골라 상대에게 공개 동의를 요청하는 화면.
    - 메시지 선택: 말풍선을 탭해서 시작/끝 지정 (보라=시작, 코랄=끝 핸들)
    - 기간으로 선택: 프리셋 또는 날짜별 대화량 막대를 탭해서 기간 지정
  보내기를 누르면 공개 요청 목록(보낸 요청)에 대기중 카드로 쌓인다.

  ⚠️ 시안(1.35배)을 다른 화면과 같은 기준으로 축소했고,
     대화·대화량 데이터는 시안 속 더미다. (API 연결 시 교체)
-->
<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProfileAvatar from '@/components/chat/ProfileAvatar.vue'

const route = useRoute()
const router = useRouter()

// 로그인/프로필 기능이 붙으면 교체
const userName = '김준형'
const friendName = String(route.query.friend ?? '김민서')
// 내가 익명으로 진행한 대화 — 실명 공개를 고를 수 없고 익명으로만 공개된다
const isAnonymousChat = route.query.anonymous === '1'

// ── 공개 범위 탭
const scopeTab = ref('messages') // 'messages' | 'period'

// ── 메시지 선택 (Figma 245:1005 의 대화 그대로)
const messages = [
  { id: 1, from: 'mine', text: '안녕하세요 민서님! 준형이에요. 좋아하는 노래가 뭐예요?' },
  { id: 2, from: 'them', text: '이찬혁의 멸종위기사랑 좋아합니다! 힙합은 안 멋져~' },
  { id: 3, from: 'mine', text: '예?? 민서님 실망이에요' },
  { id: 4, from: 'them', text: '아.. 죄송해요 준형님은 힙합 좋아하세요?' },
  { id: 5, from: 'mine', text: '저는 식케이 사랑해요' },
  { id: 6, from: 'them', text: '음. 그렇군요.' },
]
// 시안 기본값: 2번째~5번째 메시지 (6개 중 4개)
const msgStart = ref(1)
const msgEnd = ref(4)

// 말풍선 탭: 범위 밖을 누르면 그쪽으로 넓히고, 범위 안을 누르면 거기서 다시 시작
function tapMessage(i) {
  if (i < msgStart.value) msgStart.value = i
  else if (i > msgEnd.value) msgEnd.value = i
  else {
    msgStart.value = i
    msgEnd.value = i
  }
}
const msgCount = computed(() => msgEnd.value - msgStart.value + 1)

// ── 기간으로 선택 (날짜별 대화량 — 시안 245:1190 비율의 더미)
const days = [
  { label: '14일', count: 3 },
  { label: '15일', count: 3 },
  { label: '16일', count: 2 },
  { label: '17일', count: 6 },
  { label: '18일', count: 5 },
  { label: '19일', count: 5 },
  { label: '20일', count: 2 },
]
const maxCount = Math.max(...days.map((d) => d.count))

const presets = ['전체 기간', '최근 1주', '최근 1개월', '직접 선택']
const activePreset = ref('직접 선택')
// 시안 기본값: 18~20일 (3일, 대화 12개)
const dayStart = ref(4)
const dayEnd = ref(6)

function pickPreset(name) {
  activePreset.value = name
  // 더미 데이터가 7일치뿐이라 프리셋은 전부 전체 범위로 잡는다 (TODO: API)
  if (name !== '직접 선택') {
    dayStart.value = 0
    dayEnd.value = days.length - 1
  }
}

// 막대 탭: 메시지 선택과 같은 규칙 + 자동으로 '직접 선택' 프리셋
function tapDay(i) {
  activePreset.value = '직접 선택'
  if (i < dayStart.value) dayStart.value = i
  else if (i > dayEnd.value) dayEnd.value = i
  else {
    dayStart.value = i
    dayEnd.value = i
  }
}

const dayCount = computed(() => dayEnd.value - dayStart.value + 1)
const periodMsgCount = computed(() =>
  days.slice(dayStart.value, dayEnd.value + 1).reduce((sum, d) => sum + d.count, 0),
)
// '14일' → '2026.07.14' (더미 데이터가 2026년 7월 기준)
const toDate = (i) => `2026.07.${days[i].label.replace('일', '').padStart(2, '0')}`

// ── 내 이름 공개 여부 (시안 기본: 익명)
const nameMode = ref('anonymous') // 'real' | 'anonymous'

// ── 보내기 → 공개 요청 목록(보낸 요청)에 대기중 카드로 쌓인다
function send() {
  const desc =
    scopeTab.value === 'messages'
      ? `${nameMode.value === 'anonymous' ? '익명으로 ' : ''}메시지 ${msgCount.value}개 공개 요청`
      : `${toDate(dayStart.value).slice(5).replace('.', '/')} ~ ${toDate(dayEnd.value).slice(5).replace('.', '/')} 대화 공개 요청`
  // TODO: 공개 요청 생성 API 연결
  router.push({ path: '/share-requests', query: { newTo: friendName, newDesc: desc } })
}
</script>

<template>
  <div class="page">
    <div class="column">
      <!-- 요청 대상 (245:976) — 종이비행기가 내 아바타에서 상대에게 날아간다 -->
      <div class="request-to">
        <ProfileAvatar :size="44" :initial="userName[0]" />
        <span class="plane" aria-hidden="true">
          <svg
            width="20"
            height="20"
            viewBox="0 0 24 24"
            fill="none"
            xmlns="http://www.w3.org/2000/svg"
          >
            <line
              x1="22"
              y1="2"
              x2="11"
              y2="13"
              stroke="currentColor"
              stroke-width="1.8"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
            <polygon
              points="22 2 15 22 11 13 2 9 22 2"
              stroke="currentColor"
              stroke-width="1.8"
              stroke-linecap="round"
              stroke-linejoin="round"
              fill="rgba(184, 166, 232, 0.25)"
            />
          </svg>
        </span>
        <ProfileAvatar :size="44" :initial="friendName[0]" />
        <div class="req-info">
          <p class="req-title">{{ friendName }}님에게 요청을 보내요</p>
          <p class="req-sub">이 대화를 공개해도 되는지 상대방의 동의를 먼저 구해요.</p>
        </div>
      </div>

      <!-- 공개 범위 선택 (245:993) -->
      <section class="sec">
        <h2 class="sec-title">공개 범위 선택</h2>

        <div class="toggle">
          <button
            type="button"
            class="tab"
            :class="{ active: scopeTab === 'messages' }"
            @click="scopeTab = 'messages'"
          >
            메시지 선택
          </button>
          <button
            type="button"
            class="tab"
            :class="{ active: scopeTab === 'period' }"
            @click="scopeTab = 'period'"
          >
            기간으로 선택
          </button>
        </div>

        <!-- ── 메시지 선택 (245:1001) ─────────────── -->
        <template v-if="scopeTab === 'messages'">
          <p class="hint">말풍선을 탭해서 공개할 시작과 끝 메시지를 골라주세요.</p>

          <div class="range-box">
            <template v-for="(m, i) in messages" :key="m.id">
              <!-- 여기서부터 공개 (245:1012) -->
              <div v-if="i === msgStart" class="handle start">
                <span class="handle-dot" />
                <span class="handle-line" />
                <span class="handle-label">여기서부터 공개</span>
              </div>

              <div class="msg" :class="m.from === 'mine' ? 'mine' : 'them'">
                <button
                  type="button"
                  class="bubble"
                  :class="[
                    m.from === 'mine' ? 'mine' : 'them',
                    { out: i < msgStart || i > msgEnd },
                  ]"
                  @click="tapMessage(i)"
                >
                  {{ m.text }}
                </button>
              </div>

              <!-- 여기까지 공개 (245:1028) -->
              <div v-if="i === msgEnd" class="handle end">
                <span class="handle-line" />
                <span class="handle-label">여기까지 공개</span>
                <span class="handle-dot" />
              </div>
            </template>
          </div>

          <p class="hint">
            총 {{ messages.length }}개 메시지 중 {{ msgCount }}개({{ msgCount }}턴)가 공개돼요.
          </p>
        </template>

        <!-- ── 기간으로 선택 (245:1147) ───────────── -->
        <template v-else>
          <p class="hint">공개할 기간을 골라주세요. 그 기간의 대화만 상대방에게 보여요.</p>

          <div class="presets">
            <button
              v-for="p in presets"
              :key="p"
              type="button"
              class="preset"
              :class="{ active: activePreset === p }"
              @click="pickPreset(p)"
            >
              {{ p }}
            </button>
          </div>

          <div class="date-card">
            <div class="date-row">
              <div class="date-box">
                <p class="date-label">시작일</p>
                <div class="date-value">
                  <span aria-hidden="true">📅</span>
                  {{ toDate(dayStart) }}
                </div>
              </div>
              <span class="arrow" aria-hidden="true">→</span>
              <div class="date-box">
                <p class="date-label">종료일</p>
                <div class="date-value">
                  <span aria-hidden="true">📅</span>
                  {{ toDate(dayEnd) }}
                </div>
              </div>
            </div>

            <!-- 날짜별 대화량 (245:1188) — 막대를 탭해서 기간 조정 -->
            <div class="timeline-wrap">
              <p class="date-label">날짜별 대화량</p>
              <div class="timeline">
                <button
                  v-for="(d, i) in days"
                  :key="d.label"
                  type="button"
                  class="bar-col"
                  :aria-label="`${d.label} 대화 ${d.count}개`"
                  @click="tapDay(i)"
                >
                  <span
                    class="bar"
                    :class="{ selected: i >= dayStart && i <= dayEnd }"
                    :style="{ height: (d.count / maxCount) * 40 + 8 + 'px' }"
                  >
                    <!-- 선택 구간 양 끝의 핸들 점 -->
                    <span v-if="i === dayStart || i === dayEnd" class="bar-dot" />
                  </span>
                </button>
              </div>
              <div class="day-labels">
                <span
                  v-for="(d, i) in days"
                  :key="d.label"
                  :class="{ bold: i >= dayStart && i <= dayEnd }"
                >
                  {{ d.label }}
                </span>
              </div>
            </div>
          </div>

          <p class="hint">선택한 {{ dayCount }}일 동안의 대화 {{ periodMsgCount }}개가 공개돼요.</p>
        </template>
      </section>

      <!-- 내 이름 공개 여부 (245:1063) -->
      <section class="sec">
        <h2 class="sec-title">내 이름 공개 여부</h2>
        <!-- 익명으로 시작한 대화는 실명 공개를 잠근다 -->
        <p v-if="isAnonymousChat" class="hint">
          익명으로 진행한 대화는 익명으로만 공개할 수 있어요.
        </p>

        <label
          class="name-option"
          :class="{ picked: nameMode === 'real', disabled: isAnonymousChat }"
        >
          <input
            v-model="nameMode"
            type="radio"
            value="real"
            class="native"
            :disabled="isAnonymousChat"
          />
          <span class="radio" :class="{ on: nameMode === 'real' }" />
          <span class="opt-text">
            <span class="opt-title">실명으로 공개</span>
            <span class="opt-sub">{{ userName }}님의 이름이 그대로 표시돼요.</span>
          </span>
        </label>

        <label class="name-option" :class="{ picked: nameMode === 'anonymous' }">
          <input v-model="nameMode" type="radio" value="anonymous" class="native" />
          <span class="radio" :class="{ on: nameMode === 'anonymous' }" />
          <span class="opt-text">
            <span class="opt-title">익명으로 처리</span>
            <span class="opt-sub">이름 대신 “익명”으로 표시돼요. 대화 내용은 그대로 보여요.</span>
          </span>
        </label>
      </section>

      <!-- 안내 (245:1076) -->
      <div class="note">
        {{ friendName }}님이 요청을 승인해야 실제로 공개돼요. 승인 전까지는 나에게만 보여요.
      </div>
    </div>

    <!-- 하단 고정 CTA (245:1078) -->
    <div class="sticky-cta">
      <button type="button" class="cta" @click="send">공개 요청 보내기</button>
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

/* Figma 245:975 Column (810px, 1.35배) → 600px 로 축소 */
.column {
  display: flex;
  flex-direction: column;
  gap: 28px;
  width: 600px;
  max-width: 100%;
  /* 아래 고정 CTA(82px)에 내용이 가리지 않게 여유를 둔다 */
  padding: 28px 24px 120px;
}

/* ── 요청 대상 (245:976) ───────────────────────── */
.request-to {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
  border-radius: 16px;
}
.arrow {
  font-size: 18px;
  color: var(--dm-text-muted);
  flex-shrink: 0;
}

/*
  종이비행기 — 내 아바타 "앞"에서 나타나 공중에서 한 바퀴(360°) 돌고
  상대 아바타 "앞"에 정확히 멈춘 뒤 그 자리에서 사라진다.
  아바타를 침범하지 않도록 좌우 여백(margin)으로 비행 공간을 넓혀 뒀다.
  (아바타 가장자리까지 ±40px, 비행 구간은 ±30px)
*/
.plane {
  display: inline-flex;
  flex-shrink: 0;
  margin: 0 14px; /* 아바타 사이 공간을 넓힌다 */
  color: var(--dm-brand-purple);
  /* 이동(.plane)과 회전(svg)을 분리 — 회전이 구간마다 감속하지 않게 */
  animation: planeFly 2.6s ease-in-out infinite;
}
.plane svg {
  display: block;
  animation: planeSpin 2.6s ease-in-out infinite;
}
/* 이동 경로: 내 아바타 앞 → 포물선 → 상대 아바타 앞에 정지 후 소멸 */
@keyframes planeFly {
  0% {
    transform: translate(-30px, 3px) scale(0.85);
    opacity: 0;
  }
  10% {
    transform: translate(-28px, 0) scale(1);
    opacity: 1;
  }
  45% {
    transform: translate(0, -13px) scale(1);
  }
  /* 도착: 상대 아바타 바로 앞에 멈춘다 (침범하지 않는다) */
  80% {
    transform: translate(30px, 0) scale(1);
    opacity: 1;
  }
  /* 착지 임팩트 — 살짝 움츠렸다가 */
  86% {
    transform: translate(30px, 0) scale(0.85);
    opacity: 1;
  }
  /* 멈춘 자리에서 그대로 사라진다 */
  100% {
    transform: translate(30px, 0) scale(0.85);
    opacity: 0;
  }
}
/* 회전: 한 바퀴(360°)를 한 구간으로 — 중간에 멈칫하지 않는다 */
@keyframes planeSpin {
  0% {
    transform: rotate(10deg);
  }
  15% {
    transform: rotate(0deg);
  }
  20% {
    transform: rotate(0deg);
    /* 여기서부터 65%까지 한 번에 부드럽게 돈다 */
    animation-timing-function: cubic-bezier(0.45, 0.05, 0.55, 0.95);
  }
  65% {
    transform: rotate(-360deg);
  }
  100% {
    transform: rotate(-360deg);
  }
}
@media (prefers-reduced-motion: reduce) {
  .plane,
  .plane svg {
    animation: none;
  }
}
.req-info {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.req-title {
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.req-sub {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── 섹션 공통 ─────────────────────────────────── */
.sec {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.sec-title {
  font-size: 16px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.hint {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 범위 토글 (245:995 — 다른 화면 토글과 같은 패턴) */
.toggle {
  display: flex;
  gap: 4px;
  padding: 4px;
  border-radius: 12px;
  background: var(--dm-surface-violet-12);
  border: 1px solid var(--dm-border-violet-30);
}
.tab {
  flex: 1 0 0;
  min-width: 0;
  height: 34px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-family: inherit;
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

/* ── 메시지 선택 (245:1001) ────────────────────── */
.range-box {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px 16px;
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-35);
  border-radius: 16px;
}
.msg {
  display: flex;
  width: 100%;
}
.msg.mine {
  justify-content: flex-end;
}
.msg.them {
  justify-content: flex-start;
}
/* 선택 화면이라 좌우 모두 흰 말풍선 (245:1010) */
.bubble {
  max-width: 420px;
  padding: 10px 16px;
  border: 1px solid var(--dm-border-violet-30);
  background: var(--dm-surface-white-60);
  font-family: inherit;
  font-size: 14px;
  line-height: 22px;
  color: var(--dm-text-heading);
  text-align: left;
  word-break: break-word;
  cursor: pointer;
  transition:
    opacity 0.2s,
    border-color 0.2s;
}
.bubble.mine {
  border-radius: 16px 4px 16px 16px;
}
.bubble.them {
  border-radius: 4px 16px 16px 16px;
}
.bubble:hover {
  border-color: var(--dm-brand-purple);
}
/* 공개 범위 밖 메시지는 흐리게 */
.bubble.out {
  opacity: 0.4;
}

/* 시작/끝 핸들 (245:1012 / 245:1028) */
.handle {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
}
.handle-line {
  flex: 1 0 0;
  min-width: 0;
  height: 2px;
}
.handle-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  flex-shrink: 0;
}
.handle-label {
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.handle.start .handle-line,
.handle.start .handle-dot {
  background: var(--dm-brand-purple);
}
.handle.start .handle-label {
  color: var(--dm-brand-purple);
}
.handle.end .handle-line,
.handle.end .handle-dot {
  background: var(--dm-brand-coral);
}
.handle.end .handle-label {
  color: var(--dm-brand-coral);
}

/* ── 기간으로 선택 (245:1147) ──────────────────── */
.presets {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.preset {
  padding: 8px 14px;
  border: 1px solid var(--dm-border-violet-35);
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-white-55);
  font-family: inherit;
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition: background 0.2s;
}
.preset.active {
  background: var(--dm-gradient-brand);
  border-color: transparent;
  color: #fff;
}

.date-card {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 20px;
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-35);
  border-radius: 16px;
}
.date-row {
  display: flex;
  align-items: flex-end;
  gap: 12px;
}
.date-box {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.date-row .arrow {
  padding-bottom: 16px;
}
.date-label {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.date-value {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 56px;
  padding: 0 12px;
  background: var(--dm-surface-white-60);
  border: 1px solid var(--dm-border-violet-40);
  border-radius: 10px;
  font-size: 13px;
  font-weight: 500;
  color: var(--dm-text-heading);
}

/* 날짜별 대화량 막대 (245:1190 — 탭해서 기간 조정) */
.timeline-wrap {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.timeline {
  display: flex;
  align-items: flex-end;
  gap: 6px;
  height: 64px;
}
.bar-col {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  height: 100%;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
}
.bar {
  position: relative;
  width: 100%;
  border-radius: 6px;
  background: var(--dm-surface-violet-18);
  transition: background 0.2s;
}
.bar.selected {
  background: var(--dm-gradient-brand);
}
/* 선택 구간 양 끝 핸들 점 (245:1199) */
.bar-dot {
  position: absolute;
  top: -4px;
  left: 50%;
  transform: translateX(-50%);
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--dm-brand-coral);
  box-shadow: 0 0 0 2px #fff;
}
.day-labels {
  display: flex;
  gap: 6px;
}
.day-labels span {
  flex: 1 0 0;
  min-width: 0;
  font-size: 10px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}
.day-labels span.bold {
  font-weight: 700;
}

/* ── 내 이름 공개 여부 (245:1065) ──────────────── */
.name-option {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border: 1px solid rgba(184, 166, 232, 0.25);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.4);
  cursor: pointer;
  transition:
    background 0.2s,
    border-color 0.2s;
}
/* 고른 쪽은 연보라 배경 + 진보라 보더 (245:1070) */
.name-option.picked {
  background: rgba(184, 166, 232, 0.2);
  border-color: rgba(107, 77, 166, 0.5);
}
/* 익명 대화라 고를 수 없는 옵션 */
.name-option.disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.native {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
}
.radio {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  border-radius: 50%;
  border: 2px solid var(--dm-border-violet-60);
  transition: border 0.2s;
}
.radio.on {
  border: 6px solid var(--dm-brand-purple);
  background: #fff;
}
.native:focus-visible + .radio {
  outline: 2px solid var(--dm-blue-63);
  outline-offset: 2px;
}
.opt-text {
  flex: 1 0 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.opt-title {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.opt-sub {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── 안내 (245:1076) ───────────────────────────── */
.note {
  padding: 14px 16px;
  background: var(--dm-surface-violet-14);
  border: 1px solid var(--dm-border-violet-35);
  border-radius: 12px;
  font-size: 12px;
  line-height: 19px;
  color: var(--dm-text-muted);
}

/* ── 하단 고정 CTA (245:1078) ──────────────────── */
.sticky-cta {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 40;
  display: flex;
  justify-content: center;
  padding: 16px 24px;
  background: var(--dm-bg);
  border-top: 1px solid var(--dm-border-violet-40);
}
.cta {
  width: 552px;
  max-width: 100%;
  height: 50px;
  border: none;
  border-radius: 12px;
  background: var(--dm-gradient-brand);
  font-family: inherit;
  font-size: 15px;
  font-weight: 500;
  color: #fff;
  cursor: pointer;
  transition: filter 0.2s;
}
.cta:hover {
  filter: brightness(1.05);
}
</style>
