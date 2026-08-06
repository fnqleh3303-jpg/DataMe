<!--
  FriendListView = 팔로우 목록 ('/friends')
  Figma: 8-1. 내 친구 목록 (Relationship Prism)
         원본(흑백) 107:1505 / 변환본 274:958

  8-1 은 앱 셸 화면이라 확대 배율이 없다 — 시안 값을 그대로 쓴다.
    루트 1200×900, Column 760 을 가운데(x=220) 배치, padding 24 → 본문 712
    Column padding-top 40 / TitleBlock 78 / 그 아래 24+20 빈칸 / 카드 120, 간격 24

  전환 버튼은 시안에 hidden 으로 들어 있던 Tabs 프레임 규격을 그대로 썼다.
    Tabs 712×47, padding 4, Tab 350×39 두 개 (4 + 350 + 4 + 350 + 4 = 712)
    시안의 탭 이름은 "친구 목록 / 이전 대화" 였지만 팔로잉 / 팔로워 로 바꿨다.

  ⚠️ 기능이 친구 → 팔로우 로 바뀌면서 시안 문구를 갈아치웠다.
     · 제목 "내 친구" → "내 팔로우", 설명도 팔로우 기준으로 다시 썼다
     · 이름 옆 "친구" 배지 자리에는 서로 팔로우일 때만 "맞팔" 을 붙인다
     · 카드를 누르면 공개 프로필(8-2)로 간다

  목록은 GET /users/me/following · /users/me/followers 로 받는다.
  오른쪽 X 는 탭에 따라 다른 곳으로 간다 (지우는 관계의 방향이 반대다).
    · 팔로잉 탭 — 팔로우 취소 : DELETE /users/{userId}/follow
    · 팔로워 탭 — 팔로워 삭제 : DELETE /users/{userId}/follow/ban
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import FriendCard from '@/components/friend/FriendCard.vue'
import { objectParticle, withParticle } from '@/utils/korean'
import { getFollowers, getFollowing } from '@/api/user'
import { useToastStore } from '@/stores/toast'
import { useFollowStore } from '@/stores/follow'

const toast = useToastStore()
// 팔로우 상태를 사용자 검색·친구 프로필과 함께 쓴다 (한쪽에서 바꾸면 같이 반영)
const follow = useFollowStore()

/*
  ── 목록 불러오기 ────────────────────────────
  두 목록을 함께 받는다. 응답에 "맞팔인지" 가 없어서,
  양쪽에 다 있는 사람을 맞팔로 본다.
*/
const following = ref([])
const followers = ref([])
const loading = ref(false)
const loadError = ref('')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const [mine, theirs] = await Promise.all([getFollowing(), getFollowers()])
    following.value = mine
    followers.value = theirs
    // 방금 받은 목록이 곧 최신 팔로우 상태다 (스토어가 다시 묻지 않게 맞춰준다)
    follow.syncFollowing(mine)
  } catch (error) {
    loadError.value = error?.message ?? '팔로우 목록을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

onMounted(load)

/*
  ── 새로고침 없이 갱신하기 ────────────────────

  1) 다른 화면에서 팔로우를 바꾼 경우
     헤더의 사용자 검색이나 친구 공개 프로필에서 팔로우/취소하면
     스토어의 revision 이 올라간다. 그때 목록을 다시 받아 온다.

     ⚠️ followingIds 를 보고 다시 받으면 안 된다. 그 값은 요청을 보내기 전에
        미리 바뀌므로(낙관적 갱신), 목록 조회가 팔로우 요청을 앞질러 도착해
        예전 목록을 받아 온다. 화면은 새로 그려지는데 내용은 그대로였던 이유다.
        revision 은 서버가 처리한 뒤에만 올라간다.

  2) 탭을 다시 열어 본 경우
     내가 없는 동안 누가 나를 팔로우했을 수 있다. 팔로워는 내 행동으로
     바뀌는 게 아니라서 스토어만 봐서는 알 수 없으므로, 화면이 다시 보일 때 받는다.
*/
watch(
  () => follow.revision,
  () => load(),
)

function onVisibilityChange() {
  if (document.visibilityState === 'visible' && !loading.value) load()
}

onMounted(() => document.addEventListener('visibilitychange', onVisibilityChange))
onBeforeUnmount(() => document.removeEventListener('visibilitychange', onVisibilityChange))

// 나를 팔로우한 사람의 id 모음 — 맞팔 배지를 붙일 때 쓴다
const followerIds = computed(() => new Set(followers.value.map((person) => person.userId)))
const followingIds = computed(() => new Set(following.value.map((person) => person.userId)))

const tabs = computed(() => [
  {
    key: 'following',
    label: '팔로잉',
    count: following.value.length,
    hint: '내가 팔로우하는 사람',
  },
  {
    key: 'followers',
    label: '팔로워',
    count: followers.value.length,
    hint: '나를 팔로우하는 사람',
  },
])

const activeTab = ref('following')
const current = computed(() => tabs.value.find((tab) => tab.key === activeTab.value))

// 지금 탭의 전체 목록 (맞팔 여부를 붙여서 내려준다)
const source = computed(() => {
  const list = activeTab.value === 'following' ? following.value : followers.value
  const others = activeTab.value === 'following' ? followerIds.value : followingIds.value
  return list.map((person) => ({ ...person, mutual: others.has(person.userId) }))
})

/*
  ── 목록 안에서 찾기 ─────────────────────────
  이름과 닉네임(@juju) 둘 다 본다 — 헤더의 사용자 검색과 같은 기준이다.
  (여기는 이미 받아온 목록 안에서만 거른다. 서버에 다시 묻지 않는다)
*/
const keyword = ref('')
const trimmed = computed(() => keyword.value.trim().toLowerCase())
const searching = computed(() => trimmed.value.length > 0)

const people = computed(() =>
  searching.value
    ? source.value.filter(
        (person) =>
          person.name.toLowerCase().includes(trimmed.value) ||
          person.nickname.toLowerCase().includes(trimmed.value),
      )
    : source.value,
)

/*
  탭을 바꾸면 검색어를 비운다.
  안 그러면 "팔로잉에서 찾던 이름"이 팔로워에는 없어 빈 목록만 보인다.
*/
watch(activeTab, () => {
  keyword.value = ''
})

/*
  ── 오른쪽 X ─────────────────────────────────
  두 탭 모두 X 를 보여주지만 지우는 관계의 방향이 반대다.
    · 팔로잉 탭 — 내가 그 사람을 팔로우한 것을 지운다 (팔로우 취소)
    · 팔로워 탭 — 그 사람이 나를 팔로우한 것을 지운다 (팔로워 삭제)

  둘 다 목록에서 먼저 지우고 요청을 보내며, 실패하면 되돌린다.
  (버튼을 눌렀는데 아무 반응이 없으면 먹지 않은 것처럼 보이기 때문)
*/
function removePerson(person) {
  if (activeTab.value === 'following') return cancelFollow(person)
  return removeFollower(person)
}

async function cancelFollow(person) {
  const before = following.value
  following.value = following.value.filter((item) => item.userId !== person.userId)

  const result = await follow.toggle(person.userId)
  if (result.ok) {
    toast.show(`${person.name} 팔로우를 취소했어요.`)
  } else {
    following.value = before
    toast.show(result.message ?? '팔로우 취소에 실패했어요.')
  }
}

async function removeFollower(person) {
  const before = followers.value
  followers.value = followers.value.filter((item) => item.userId !== person.userId)

  const result = await follow.removeFollower(person.userId)
  if (result.ok) {
    toast.show(`${person.name}${objectParticle(person.name)} 팔로워에서 지웠어요.`)
  } else {
    followers.value = before
    toast.show(result.message ?? '팔로워 삭제에 실패했어요.')
  }
}
</script>

<template>
  <div class="page">
    <div class="column">
      <header class="title-block">
        <p class="eyebrow">팔로우</p>
        <h1 class="title">내 팔로우</h1>
        <p class="lead">팔로우한 사람의 공개 프로필을 보고 AI와 대화할 수 있어요.</p>
      </header>

      <!-- 시안 Tabs 규격 (712×47, 탭 350×39) -->
      <div class="tabs" role="tablist">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          class="tab"
          :class="{ active: activeTab === tab.key }"
          :aria-selected="activeTab === tab.key"
          :title="tab.hint"
          @click="activeTab = tab.key"
        >
          {{ tab.label }}
          <span class="count">{{ tab.count }}</span>
        </button>
      </div>

      <!-- 지금 탭의 목록 안에서 이름·닉네임으로 찾는다 -->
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
          type="search"
          class="input"
          placeholder="이름 또는 닉네임 검색"
          :aria-label="`${current.hint} 중에서 이름 또는 닉네임 검색`"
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

      <p class="hint">
        {{
          searching
            ? `“${keyword.trim()}” 검색 결과 ${people.length}명`
            : `${current.hint} ${current.count}명`
        }}
      </p>

      <p v-if="loadError" class="empty">{{ loadError }}</p>
      <p v-else-if="loading" class="empty">불러오는 중이에요…</p>

      <ul v-else-if="people.length" class="friends">
        <FriendCard
          v-for="person in people"
          :key="person.userId"
          :name="person.name"
          :image-url="person.userImageUrl"
          :handle="person.nickname"
          :badge="person.mutual ? '맞팔' : ''"
          :to="`/friends/${person.userId}`"
          :cancel-label="activeTab === 'following' ? '팔로우 취소' : '팔로워 삭제'"
          :busy="follow.pendingIds.has(person.userId)"
          @cancel="removePerson(person)"
        />
      </ul>
      <p v-else class="empty">
        {{
          searching
            ? `“${keyword.trim()}”${withParticle(keyword.trim())} 맞는 사람이 없어요.`
            : activeTab === 'following'
              ? '아직 팔로우한 사람이 없어요.'
              : '아직 팔로워가 없어요.'
        }}
      </p>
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

/* 시안 Column 760 ÷ 배율 없음, 좌우 padding 24 → 본문 712 */
.column {
  width: min(760px, 100%);
  padding: 40px 24px 48px;
}

/* 라벨 14 + 8 + 제목 31 + 8 + 설명 17 = 78 (시안 TitleBlock 높이) */
.title-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.eyebrow {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.title {
  font-size: 26px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.lead {
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* ── 팔로잉 / 팔로워 전환 ──────────────────── */
.tabs {
  display: flex;
  gap: 4px;
  height: 47px;
  /* 시안 Tabs 는 TitleBlock 아래 24 빈칸 뒤에 온다 */
  margin-top: 24px;
  padding: 4px;
  border-radius: 12px;
  background: var(--dm-surface-violet-12);
}
.tab {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.24s ease,
    color 0.24s ease;
}
.tab:hover:not(.active) {
  color: var(--dm-brand-purple);
}
.tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
}

/* 숫자는 살짝 흐리게 붙여 둔다 */
.count {
  font-weight: 700;
  color: var(--dm-brand-purple);
}
.tab.active .count {
  color: var(--dm-text-on-brand-faint);
}

/* ── 목록 안 검색 (헤더 사용자 검색과 같은 모양) ── */
.search {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 16px;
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

.hint {
  margin-top: 12px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

@media (prefers-reduced-motion: reduce) {
  .search,
  .clear {
    transition: none;
  }
}

/* 시안: 카드 사이 간격 24 */
.friends {
  display: flex;
  flex-direction: column;
  gap: 24px;
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

.empty {
  margin-top: 40px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}

@media (prefers-reduced-motion: reduce) {
  .tab {
    transition: none;
  }
}
</style>
