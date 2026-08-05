<!--
  FriendProfileView = 내 친구 공개 프로필 ('/friends/:id')
  Figma: 8-2. 내 친구 공개 프로필 (Relationship Prism) — 원본(흑백) 107:1616
         8-3. 친구 공개 대화 목록 (Relationship Prism) — 원본(흑백) 107:2331

  두 시안을 한 화면에 나란히 놓는다.
    왼쪽  = 8-2 의 프로필 박스
    오른쪽 = 8-3 의 공개 대화 목록 박스 (시안에서는 Modal 이었다)

  폭 비율은 시안의 박스 크기를 그대로 쓴다.
    8-2 Column 560 : 8-3 Modal 640  →  flex: 560 / flex: 640
    컨테이너 1024 (5-1 내 프로필 · 4-3 검토 화면과 같은 값), 본문 976, gap 16
    → 왼쪽 약 448 / 오른쪽 약 512

  관계별로 보기
    친구는 관계마다 다른 프로필을 공개한다. 왼쪽 프로필의 관계 버튼을 누르면
    · 왼쪽: AI 한마디 · 대표 성향 · 축 점수 · 대화 속 역할이 그 관계 값으로 바뀌고
    · 오른쪽: 그 관계로 공개한 대화만 남는다 (종합은 전부)
    · 궁합(8-7)도 지금 보고 있는 관계의 점수로 계산된다
  데이터는 base(종합)에 관계별 덮어쓰기를 얹는 방식이다 — 관계마다 무엇이
  달라지는지가 한눈에 보이고 중복도 없다.

  ⚠️ 두 시안 모두 안쪽 노드 트리는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료는 이것뿐이다.
       · 8-2: 프레임 1200×1000, Column 560×879 (가운데 x=320)
              글 "유머로 마음을 여는 공감형"(흰 글자), "✦ AI 한마디", "● 대표 성향",
                 "◎ 대화 속 역할", "● 4개 공개 중", "공개 대화 보기",
                 "실제 인물이 아닌 대화 데이터를 기반으로 만든 AI 프로필입니다."
              색 AI Card #111111(어두운 카드) / Traits·Spectrum #f6f6f6 /
                 Track #dddddd + Bar #111111(90%) / Chip #f3f3f3 / Seg·SegTab #f2f2f2 /
                 배지 친구 #eef7f0·#39724a, 연인 #fde9f0·#9d3b63
       · 8-3: 프레임 1200×1000, Modal 640×579 (가운데 x=280)  — 나머지는 PublicConvoList 주석
     섹션 순서와 간격은 내 구성이다. 한도가 풀리면 107:1616 · 107:2331 을 열어 맞춰야 한다.

  ⚠️ 공개 프로필 조회 API 가 아직 없어서 화면에 보여줄 데이터가 없다.
     예전에 넣어둔 세 사람(김민주·김민서·김준형)은 걷어냈다 — 모르는 id 로 들어와도
     1번을 대신 보여주는 바람에 /friends/31023012 같은 주소에서도 사람이 나왔다.
     API 가 생기면 friend 에 응답을 담기만 하면 아래 화면은 그대로 동작한다.
-->
<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import FriendProfileCard from '@/components/friend/FriendProfileCard.vue'
import { useRoute, useRouter } from 'vue-router'
import PublicConvoList from '@/components/friend/PublicConvoList.vue'
import PublicConvoDetail from '@/components/friend/PublicConvoDetail.vue'
import RelationSetupModal from '@/components/friend/RelationSetupModal.vue'
import MatchModal from '@/components/friend/MatchModal.vue'
import * as personaApi from '@/api/personaChat'
import { useToastStore } from '@/stores/toast'
import { useFollowStore } from '@/stores/follow'

const route = useRoute()
const router = useRouter()
const toast = useToastStore()
const follow = useFollowStore()

/*
  ⚠️ 공개 프로필 조회 API 가 아직 없다.
     예전에는 김민주·김민서·김준형 세 사람을 이 파일에 박아두고, 모르는 id 가
     들어오면 1번(김민주)으로 대신 보여줬다. 그래서 /friends/31023012 같은
     주소로도 엉뚱한 사람이 나왔다.
     지어낸 사람을 보여주느니 비워 두는 편이 맞아 데이터를 걷어냈다.
     API 가 생기면 여기서 받아 friend 에 담으면 아래 화면은 그대로 동작한다.
*/
const friend = ref(null)

// 궁합 계산에 쓰는 내 축 점수 — 프로필 API 가 붙으면 spectrum 에서 받아온다
const myAxes = ref([])

/*
  좋아요·싫어요를 사람별로 나누는 이름.
  대화 id 가 사람마다 1,2,3 으로 겹쳐서, 이걸 안 붙이면
  민주의 1번 대화에 누른 게 준형의 1번 대화에도 켜진다.
  (friends 객체에는 id 칸이 없어 라우트 값을 쓴다)
*/
const reactionScope = computed(() => `friend-${route.params.id ?? 1}`)

// ── 관계별 보기 ──────────────────────────────
const activeView = ref('all')

// base(종합) 위에 고른 관계의 값만 덮어쓴다
const view = computed(() => {
  if (!friend.value) return null
  const picked = friend.value.views.find((item) => item.key === activeView.value)
  return { ...friend.value.base, ...picked }
})

// 종합은 전부, 관계 보기는 그 관계로 공개한 대화만
const visibleConvos = computed(() => {
  const convos = friend.value?.convos ?? []
  return activeView.value === 'all'
    ? convos
    : convos.filter((convo) => convo.view === activeView.value)
})

/*
  8-4 · 8-5 · 8-7 은 페이지가 아니라 가운데 뜨는 모달이다.
  뒤 배경은 그대로 두고 그 위에 상자만 띄운다.
*/
const picked = ref(null)
const setupOpen = ref(false)
const matchOpen = ref(false)

/*
  친구가 바뀌면(주소 이동) 보기와 열려 있던 모달을 되돌린다.
  단, 홈의 "친구의 공유 대화"에서 특정 대화를 눌러 들어온 경우(?convo=3)는
  그 대화를 바로 열어 준다.
*/
watch(friend, () => {
  activeView.value = 'all'
  setupOpen.value = false
  matchOpen.value = false

  const wanted = Number(route.query.convo)
  picked.value = wanted
    ? (friend.value?.convos ?? []).find((convo) => convo.id === wanted) ?? null
    : null
})

// 관계를 바꾸면 그 관계에 없는 대화가 열려 있을 수 있으니 상세를 닫는다
watch(activeView, () => {
  picked.value = null
})

/*
  ── 팔로우 ───────────────────────────────────
  상태는 스토어가 들고 있다 (사용자 검색·팔로우 목록과 공유).
  주소의 :id 가 이 사람의 userId 다.
*/
const ownerId = computed(() => Number(route.params.id) || null)
// 스토어 state 를 직접 읽는다 (함수로 감싸면 Set 교체를 못 따라간다)
const isFollowing = computed(() => follow.followingIds.has(ownerId.value))
const followPending = computed(() => follow.pendingIds.has(ownerId.value))

onMounted(() => follow.ensureLoaded())

async function onFollow() {
  if (!ownerId.value) return
  const wasFollowing = isFollowing.value
  const result = await follow.toggle(ownerId.value)
  if (!result.ok) {
    if (result.message) toast.show(result.message)
    return
  }
  const name = friend.value?.name ?? '상대'
  toast.show(wasFollowing ? `${name} 팔로우를 취소했어요.` : `${name}을 팔로우했어요.`)
}

/*
  ── 친구 AI 와 대화 시작 ─────────────────────
  관계 설정 상자에서 고른 값으로 대화를 만들고(POST /persona-chats),
  메시지함의 "보낸 대화" 탭에서 그 대화를 열어 준다.
*/
const starting = ref(false)

async function startChat({ relationName, isCustom, isAnonymous }) {
  // 주소의 :id 가 페르소나 주인의 사용자 ID 다
  const ownerId = Number(route.params.id)
  if (!ownerId) {
    toast.show('상대를 찾을 수 없어요')
    return
  }
  if (starting.value) return
  starting.value = true

  try {
    const { personaChatId } = await personaApi.createChat({
      ownerId,
      relationName,
      isCustom,
      isAnonymous,
    })
    setupOpen.value = false
    router.push({ path: '/messages', query: { tab: 'sent', chat: personaChatId } })
  } catch (error) {
    // 명세의 실패 이유를 사람 말로 (403 공개 안 함 / 404 없음 / 422 분석 미완료)
    toast.show(
      error.status === 403
        ? '상대가 프로필을 공개하지 않아 대화할 수 없어요'
        : error.status === 404
          ? '상대를 찾을 수 없어요'
          : error.status === 422
            ? '상대의 분석이 아직 끝나지 않아 대화할 수 없어요'
            : error.status === 400
              ? '관계 설명을 다시 확인해주세요'
              : error.message,
    )
  } finally {
    starting.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="container">
      <!-- 공개 프로필 조회 API 가 붙기 전까지는 보여줄 게 없다 -->
      <p v-if="!friend" class="notice">
        아직 다른 사용자의 공개 프로필을 볼 수 없어요.
        <span class="notice-sub">공개 프로필 기능이 준비되면 여기에서 확인할 수 있어요.</span>
      </p>

      <div v-else class="body">
        <!-- ── 왼쪽: 8-2 프로필 박스 (9번 공유 설정 화면과 같은 부품) ── -->
        <FriendProfileCard
          class="profile"
          :name="friend.name"
          :image-url="friend.imageUrl"
          :nickname="friend.nickname"
          :badge="friend.relation"
          :view="view"
          :views="friend.views"
          v-model:active-view="activeView"
        >
          <template #actions>
            <!--
              시안 Add(친구 추가) 자리 — 기능이 팔로우로 바뀌어 문구만 갈았다.
              색은 시안 그대로 #eef7f0 바탕 + #53a66f 보더 (이 화면의 초록 계열)
            -->
            <button
              type="button"
              class="mini add"
              :class="{ done: isFollowing }"
              :aria-pressed="isFollowing"
              :disabled="followPending"
              @click="onFollow"
            >
              <svg width="12" height="12" viewBox="0 0 12 12" fill="none" aria-hidden="true">
                <path
                  v-if="isFollowing"
                  d="M2.5 6.2 L4.9 8.6 L9.5 3.6"
                  stroke="currentColor"
                  stroke-width="1.5"
                />
                <path v-else d="M6 2.2 V9.8 M2.2 6 H9.8" stroke="currentColor" stroke-width="1.5" />
              </svg>
              {{ isFollowing ? '팔로잉' : '팔로우' }}
            </button>

            <!-- 시안 Msg — #111111 어두운 채움 + 흰 글자 → 브랜드 그라데이션 -->
            <!-- 누르면 8-5. 관계 설정 상자가 가운데 뜬다 -->
            <button type="button" class="mini msg" @click="setupOpen = true">
              <!-- 8-1 카드에 있던 것과 같은 종이비행기 (선 2개) -->
              <svg width="12" height="12" viewBox="0 0 17 17" fill="none" aria-hidden="true">
                <path
                  d="M1.5 8.5 L15.5 1.5 L8.5 15.5 L7 9.9 Z"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-linejoin="round"
                />
                <path d="M7 9.9 L15.5 1.5" stroke="currentColor" stroke-width="1.6" />
              </svg>
              메시지 전송
            </button>
          </template>

          <template #footer>
            <!-- 누르면 8-7. 궁합 상자가 가운데 뜬다 -->
            <button type="button" class="match-btn" @click="matchOpen = true">
              나와 {{ friend.name }}의 궁합 보기
            </button>
          </template>
        </FriendProfileCard>

        <!-- ── 오른쪽: 8-3 공개 대화 목록 박스 ────── -->
        <PublicConvoList
          class="convo-panel"
          :scope="reactionScope"
          :name="friend.name"
          :convos="visibleConvos"
          :view-label="activeView === 'all' ? '' : view.label"
          @open="picked = $event"
        />
      </div>
    </div>

    <!-- 아래 세 개는 모두 페이지를 옮기지 않고 뒤 배경 위에 가운데 뜬다 -->
    <template v-if="friend">
      <!-- 8-4. 공개 대화 상세 -->
      <PublicConvoDetail
        :convo="picked"
        :scope="reactionScope"
        :name="friend.name"
        :relation="friend.relation"
        @close="picked = null"
      />

      <!-- 8-5. 친구와 대화 (관계 설정) -->
      <RelationSetupModal
        :open="setupOpen"
        :name="friend.name"
        :relation="friend.relation"
        :starting="starting"
        @close="setupOpen = false"
        @start="startChat"
      />

      <!-- 8-7. 친구와의 궁합 — 지금 보고 있는 관계의 점수로 계산된다 -->
      <MatchModal
        :open="matchOpen"
        :name="friend.name"
        :friend-axes="view.axes"
        :my-axes="myAxes"
        :summary="view.matchNote"
        @close="matchOpen = false"
      />
    </template>
  </div>
</template>
<style scoped>
/* 공개 프로필 API 준비 전 안내 */
.notice {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 48px 0;
  padding: 28px 24px;
  border-radius: 16px;
  background: rgba(0, 0, 0, 0.04);
  text-align: center;
  font-size: 15px;
  color: #555;
}
.notice-sub {
  font-size: 13px;
  color: #888;
}

.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding-bottom: 64px;
}

/* 5-1 내 프로필과 같은 격자 */
.container {
  width: min(1024px, 100% - 48px);
}
.body {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  padding: 24px;
}

/*
  두 박스 폭은 시안 박스 크기를 비율로 쓴다.
  8-2 Column 560 : 8-3 Modal 640 → 본문 976 - gap 16 = 960 을 448 : 512 로 나눈다.
  (박스 안쪽 모양은 FriendProfileCard · PublicConvoList 가 가지고 있다)
*/
.profile {
  flex: 560 1 0;
  min-width: 0;
}
.convo-panel {
  flex: 640 1 0;
  min-width: 0;
}

/*
  아래 두 묶음은 슬롯으로 넘기는 버튼들이다.
  슬롯 내용은 넘기는 쪽(이 파일) 범위로 컴파일되므로 스타일도 여기 둔다.
*/

/* ── 이름 오른쪽 버튼 두 개 ────────────────── */
.mini {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 10px;
  border: none;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  cursor: pointer;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    filter 0.24s ease,
    background 0.24s ease,
    color 0.24s ease;
}
.mini:hover {
  transform: translateY(-1px);
}
.mini:active {
  transform: scale(0.97);
}

/* 시안 Add — #eef7f0 바탕 + #53a66f 보더 (팔로우 버튼) */
.mini.add {
  box-shadow: inset 0 0 0 1px var(--dm-spring-green-40);
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.mini.add:hover {
  background: var(--dm-spring-green-77-35);
}
/* 이미 팔로우한 상태(= 팔로잉)는 보더를 지워 눌린 느낌만 남긴다 */
.mini.add.done {
  box-shadow: none;
  background: var(--dm-surface-violet-12);
  color: var(--dm-text-muted);
}

/* 시안 Msg — #111111 어두운 채움 + 흰 글자 */
.mini.msg {
  background: var(--dm-gradient-brand);
  color: #fff;
}
.mini.msg:hover {
  filter: brightness(0.95) saturate(1.1);
}

/* ── 궁합 버튼 ─────────────────────────────── */
.match-btn {
  margin-top: 8px;
  width: 100%;
  padding: 12px 16px;
  border: none;
  border-radius: 10px;
  background: var(--dm-gradient-brand);
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: #fff;
  cursor: pointer;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    filter 0.24s ease;
}
.match-btn:hover {
  transform: translateY(-1px);
  filter: brightness(0.95) saturate(1.1);
}
.match-btn:active {
  transform: scale(0.98);
}

@media (prefers-reduced-motion: reduce) {
  .match-btn,
  .mini {
    transition: none;
  }
  .match-btn:hover,
  .match-btn:active,
  .mini:hover,
  .mini:active {
    transform: none;
  }
}

/* 좁아지면 두 박스를 위아래로 쌓는다 */
@media (max-width: 1000px) {
  .body {
    flex-direction: column;
  }
  .profile,
  .convo-panel {
    flex: 1 1 auto;
    width: 100%;
  }
}
@media (max-width: 640px) {
  .body {
    padding-inline: 0;
  }
}
</style>
