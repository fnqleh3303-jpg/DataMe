<!--
  UserSearchModal = 사용자 검색 — 가운데 뜨는 모달
  Figma: 8-8.   사용자 검색 (결과)              — 원본(흑백) 107:5114
         8-8-a. 사용자 검색 (빈 상태 · 최근 검색) — 원본(흑백) 107:5221

  ⚠️ 구조를 시안과 다르게 했다 (요청).
     시안은 두 화면 모두 Header 1200×100 + Header 1200×67 + Wrap 1200×733 로
     페이지 하나를 통째로 쓴다. 여기서는 상단 네비게이션의 돋보기를 누르면
     뒤 배경을 흐린 채 가운데 상자로 뜨게 했다. 두 화면은 한 상자의 두 상태다.
       · 검색어가 없으면  → 8-8-a (최근 검색)
       · 검색어가 있으면  → 8-8   (결과)

  ⚠️ 시안의 안쪽 노드 트리는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료는 이것뿐이다.
       · 글: "이름 또는 닉네임 검색" (#9c9c9c 입력 힌트)
       · 프레임 이름: Row(선 #f7f7f7) / Add(#eef7f0 바탕 + #53a66f 보더) / Badge
     생김새는 시안 대신 이 서비스의 규칙(카드 · 배지 · 초록 팔로우 버튼 ·
     호버 확대)으로 다시 만들었다.

  검색은 GET /users/search 로 서버에 묻는다 (디바운스 300ms).
  최근 검색은 이 화면 안에서만 기억한다 — 검색한 말이 쌓이고, 새로 고치면 사라진다.
-->
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import BaseModal from '@/components/common/BaseModal.vue'
import avatarDefault from '@/assets/icons/avatar-default.svg'
import { withParticle } from '@/utils/korean'
import { searchUsers } from '@/api/user'
import { useFollowStore } from '@/stores/follow'
import { useToastStore } from '@/stores/toast'

const props = defineProps({
  open: { type: Boolean, default: false },
})

const emit = defineEmits(['close'])

/*
  팔로우 상태는 스토어가 들고 있다 (친구 프로필·팔로우 목록과 공유).
  검색 응답에 "팔로우 중인지" 가 없어서, 스토어가 내 팔로잉 목록과 대조해준다.
*/
const follow = useFollowStore()
const toast = useToastStore()

async function onFollow(person) {
  const result = await follow.toggle(person.userId)
  if (!result.ok && result.message) {
    toast.show(result.message)
    return
  }
  if (result.ok) {
    toast.show(
      result.following ? `${person.name}을 팔로우했어요.` : `${person.name} 팔로우를 취소했어요.`,
    )
  }
}

const keyword = ref('')
const trimmed = computed(() => keyword.value.trim())

const results = ref([])
const loading = ref(false)
const error = ref('')

/*
  글자를 칠 때마다 서버에 묻지 않도록 조금 기다렸다가 한 번만 보낸다.
  또 늦게 도착한 옛 응답이 새 결과를 덮어쓰지 않도록 요청마다 번호를 매긴다.
  (빨리 치면 "김" 응답이 "김민주" 응답보다 늦게 올 수 있다)
*/
const DEBOUNCE_MS = 300
let timer = null
let latest = 0

async function runSearch(word) {
  const seq = ++latest
  loading.value = true
  error.value = ''

  try {
    const found = await searchUsers(word)
    if (seq !== latest) return // 더 새 요청이 있으면 이 응답은 버린다
    results.value = found
  } catch (e) {
    if (seq !== latest) return
    results.value = []
    error.value = e?.message ?? '검색에 실패했어요.'
  } finally {
    if (seq === latest) loading.value = false
  }
}

watch(trimmed, (word) => {
  clearTimeout(timer)

  if (!word) {
    latest += 1 // 진행 중이던 요청 결과를 무시한다
    results.value = []
    loading.value = false
    error.value = ''
    return
  }

  timer = setTimeout(() => runSearch(word), DEBOUNCE_MS)
})

onBeforeUnmount(() => clearTimeout(timer))

// 최근 검색 — 최대 6개, 같은 말은 위로 올린다
const recent = ref([])

function remember(word) {
  const value = word.trim()
  if (!value) return
  recent.value = [value, ...recent.value.filter((item) => item !== value)].slice(0, 6)
}
function dropRecent(word) {
  recent.value = recent.value.filter((item) => item !== word)
}

function pickRecent(word) {
  keyword.value = word
  remember(word)
}

/*
  결과를 눌렀을 때는 검색어만 기록한다.
  상자를 여기서 닫으면 링크가 사라져 이동이 취소되므로,
  닫는 일은 AppHeader 가 주소 변화를 보고 맡는다.
*/
function goProfile() {
  remember(keyword.value)
}

// 다시 열 때마다 검색어를 비우고, 팔로우 상태를 준비한다
watch(
  () => props.open,
  (open) => {
    if (!open) return
    keyword.value = ''
    follow.ensureLoaded()
  },
)
</script>

<template>
  <BaseModal :open="open" :width="560" title="사용자 검색" @close="emit('close')">
    <!-- 검색창 — 열리면 바로 여기로 포커스가 온다 -->
    <div class="search">
      <svg
        class="search-icon"
        width="16"
        height="16"
        viewBox="0 0 16 16"
        fill="none"
        aria-hidden="true"
      >
        <circle cx="7" cy="7" r="4.6" stroke="currentColor" stroke-width="1.5" />
        <path d="M10.5 10.5 L14 14" stroke="currentColor" stroke-width="1.5" />
      </svg>
      <input
        v-model="keyword"
        data-autofocus
        type="search"
        class="input"
        placeholder="이름 또는 닉네임 검색"
        aria-label="이름 또는 닉네임 검색"
        @keydown.enter="remember(keyword)"
      />
      <button
        v-if="keyword"
        type="button"
        class="clear"
        aria-label="검색어 지우기"
        title="검색어 지우기"
        @click="keyword = ''"
      >
        <svg width="12" height="12" viewBox="0 0 12 12" fill="none" aria-hidden="true">
          <path d="M3 3 L9 9 M9 3 L3 9" stroke="currentColor" stroke-width="1.5" />
        </svg>
      </button>
    </div>

    <!-- ── 8-8-a. 검색어가 없을 때 : 최근 검색 ── -->
    <template v-if="!trimmed">
      <header class="sec-head">
        <h3 class="sec-title">최근 검색</h3>
        <button v-if="recent.length" type="button" class="text-btn" @click="recent = []">
          모두 지우기
        </button>
      </header>

      <ul v-if="recent.length" class="recent">
        <li v-for="word in recent" :key="word" class="recent-item">
          <button type="button" class="recent-word" @click="pickRecent(word)">
            <svg width="13" height="13" viewBox="0 0 16 16" fill="none" aria-hidden="true">
              <circle cx="8" cy="8" r="6" stroke="currentColor" stroke-width="1.4" />
              <path d="M8 4.8 V8 L10.4 9.6" stroke="currentColor" stroke-width="1.4" />
            </svg>
            {{ word }}
          </button>
          <button
            type="button"
            class="recent-drop"
            :aria-label="`${word} 지우기`"
            @click="dropRecent(word)"
          >
            <svg width="11" height="11" viewBox="0 0 12 12" fill="none" aria-hidden="true">
              <path d="M3 3 L9 9 M9 3 L3 9" stroke="currentColor" stroke-width="1.5" />
            </svg>
          </button>
        </li>
      </ul>
      <p v-else class="empty">
        <span class="empty-icon" aria-hidden="true">🔍</span>
        최근 검색한 기록이 없어요.
        <span class="empty-sub">이름이나 닉네임으로 사람을 찾아보세요.</span>
      </p>
    </template>

    <!-- ── 8-8. 검색어가 있을 때 : 결과 ────────── -->
    <template v-else>
      <header class="sec-head">
        <h3 class="sec-title">
          {{ loading ? '검색 중…' : `결과 ${results.length}명` }}
        </h3>
      </header>

      <ul v-if="results.length" class="results">
        <li v-for="person in results" :key="person.userId" class="row">
          <RouterLink :to="`/friends/${person.userId}`" class="row-main" @click="goProfile">
            <img :src="person.userImageUrl || avatarDefault" alt="" class="avatar" />
            <span class="info">
              <span class="name-row">
                <span class="name">{{ person.name }}</span>
              </span>
              <span class="handle">@{{ person.nickname }}</span>
            </span>
          </RouterLink>

          <!-- 시안 Add — #eef7f0 바탕 + #53a66f 보더 (8-2 팔로우 버튼과 같은 색) -->
          <!-- 스토어 state 를 직접 읽는다 (함수로 감싸면 Set 교체를 못 따라간다) -->
          <button
            type="button"
            class="follow"
            :class="{ done: follow.followingIds.has(person.userId) }"
            :aria-pressed="follow.followingIds.has(person.userId)"
            :disabled="follow.pendingIds.has(person.userId)"
            @click="onFollow(person)"
          >
            {{ follow.followingIds.has(person.userId) ? '팔로잉' : '팔로우' }}
          </button>
        </li>
      </ul>
      <p v-else-if="error" class="empty">
        <span class="empty-icon" aria-hidden="true">⚠️</span>
        {{ error }}
      </p>
      <p v-else-if="!loading" class="empty">
        <span class="empty-icon" aria-hidden="true">🙂</span>
        “{{ trimmed }}”{{ withParticle(trimmed) }} 맞는 사람이 없어요.
        <span class="empty-sub">닉네임으로도 찾을 수 있어요.</span>
      </p>
    </template>
  </BaseModal>
</template>

<style scoped>
/* ── 검색창 ───────────────────────────────── */
.search {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  border-radius: 12px;
  background: var(--dm-surface-white-60);
  transition: box-shadow 0.2s ease;
}
.search:focus-within {
  box-shadow: inset 0 0 0 1px var(--dm-brand-purple);
}
.search-icon {
  flex-shrink: 0;
  color: var(--dm-text-muted);
}
.input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.input::placeholder {
  color: var(--dm-text-placeholder);
}
.input:focus {
  outline: none;
}
/* 브라우저가 붙이는 기본 지우기 아이콘은 숨기고 우리 버튼을 쓴다 */
.input::-webkit-search-cancel-button {
  appearance: none;
}
.clear {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: var(--dm-surface-violet-18);
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s;
}
.clear:hover {
  background: var(--dm-brand-purple);
  color: #fff;
}

/* ── 구역 머리 ────────────────────────────── */
.sec-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-top: -4px;
}
.sec-title {
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.text-btn {
  padding: 0;
  border: none;
  background: transparent;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
  cursor: pointer;
  transition: color 0.2s;
}
.text-btn:hover {
  color: var(--dm-brand-purple);
}

/* ── 최근 검색 (8-8-a) ────────────────────── */
.recent {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.recent-item {
  display: flex;
  align-items: center;
  gap: 6px;
  border-radius: 10px;
  transition: background 0.2s ease;
}
.recent-item:hover {
  background: var(--dm-surface-violet-12);
}
.recent-word {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: none;
  background: transparent;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: left;
  cursor: pointer;
}
.recent-word svg {
  flex-shrink: 0;
  color: var(--dm-text-placeholder);
}
.recent-drop {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  margin-right: 6px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--dm-text-placeholder);
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s;
}
.recent-drop:hover {
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}

/* ── 결과 (8-8) ───────────────────────────── */
.results {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}
/* 다른 목록들과 같은 호버 확대 */
.row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.row:hover {
  transform: translateY(-2px) scale(1.01);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}

.row-main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
}
.avatar {
  display: block;
  flex-shrink: 0;
  width: 48px;
  height: 48px;
}
.info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.name-row {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.name {
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.28s ease;
}
.row:hover .name {
  color: var(--dm-brand-purple);
}
.handle {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}
.summary {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 시안 Add — 연한 초록 + 초록 보더 (8-2 와 같은 색) */
.follow {
  flex-shrink: 0;
  padding: 7px 12px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-spring-green-40);
  border-radius: 8px;
  background: var(--dm-spring-green-77-30);
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-spring-green-40);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.24s ease,
    color 0.24s ease,
    box-shadow 0.24s ease;
}
.follow:hover {
  background: var(--dm-spring-green-77-35);
}
/* 이미 팔로우한 상태는 보더를 지워 눌린 느낌만 남긴다 */
.follow.done {
  box-shadow: none;
  background: var(--dm-surface-violet-12);
  color: var(--dm-text-muted);
}
.follow.done:hover {
  background: var(--dm-surface-violet-18);
}
/* 요청이 나가 있는 동안 (연타 방지) */
.follow:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* ── 빈 상태 ──────────────────────────────── */
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 32px 0 24px;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
}
.empty-icon {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  margin-bottom: 4px;
  border-radius: 50%;
  background: var(--dm-surface-violet-12);
  font-size: 20px;
  line-height: 1;
}
.empty-sub {
  font-size: 12px;
  color: var(--dm-text-muted);
}

@media (prefers-reduced-motion: reduce) {
  .row,
  .name,
  .search,
  .clear,
  .follow,
  .recent-item,
  .recent-drop {
    transition: none;
  }
  .row:hover {
    transform: none;
  }
}
</style>
