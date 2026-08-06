<!--
  ShareSettingsView = 내 프로필 공유 설정 ('/share')
  Figma: 9. 내 프로필 공유 설정 (Relationship Prism) — 원본(흑백) 107:1908

  내 프로필(5-1) 헤더의 "공유" 버튼으로 들어온다.

  이 화면은 두 가지를 한 번에 한다.
    1. 어느 관계로 보여줄지 고르기 (여기서 고르는 건 관계뿐)
    2. 그렇게 고른 프로필이 상대에게 어떻게 보이는지 미리 보기

  미리보기는 8-2(친구 공개 프로필) 화면과 **같은 부품**을 쓴다.
    왼쪽  FriendProfileCard  — 친구 화면의 프로필 박스 그대로
    오른쪽 PublicConvoList   — 친구 화면의 공개 대화 목록 그대로
  같은 부품이라 "미리보기와 실제가 다르다" 는 일이 생기지 않는다.
  다만 내 프로필이므로 팔로우 · 메시지 전송 · 궁합 버튼은 넘기지 않는다.
  (관계도 페이지 위쪽에서 고르니 박스 안 관계 버튼은 비워 둔다)

  ⚠️ 시안의 안쪽 구조는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료만 옮겼다.
       · 프레임 1200×1000, Wrap 1200×900 (좁은 컬럼이 아니라 화면 전체를 쓴다)
       · 프레임 이름: Preview Card / ToggleRow(보더 #ececec) /
                      LinkBox(#f5f5f5) / Seg · SegTab(#f2f2f2)
       · 색: 배지 친구 #eef7f0·#39724a, 연인 #fde9f0·#9d3b63 / "● N개 공개 중" #53a66f
     배치와 간격은 내 구성이다. 한도가 풀리면 107:1908 을 열어 맞춰야 한다.

  공개 설정은 서버에서 받아온다.
    GET   /profile-shares/me   — 공유 주소(/u/{userId}) + 관계별 공개 여부 · 프로필 유무
    PATCH /profile-shares/me   — 스위치를 누르면 그 관계만 바꿔 보낸다
  미리보기는 내 프로필 API(관계별 spectrum · word-habits)로 채운다.
  (공개 프로필 API 는 비공개 관계를 안 주므로 미리보기에는 쓸 수 없다)
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import FriendProfileCard from '@/components/friend/FriendProfileCard.vue'
import PublicConvoList from '@/components/friend/PublicConvoList.vue'
import PublicConvoDetail from '@/components/friend/PublicConvoDetail.vue'
import { usePublicConvoStore } from '@/stores/publicConvos'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { getMyInfo } from '@/api/user'
import { getMyShareSettings, updateMyShareSettings } from '@/api/profileShare'
import { fetchProfileBundle } from '@/api/profile'
import { toCloudWords } from '@/utils/wordCloud'

const publicConvoStore = usePublicConvoStore()
// 미리보기에 넣을 공개 대화를 받아올 때 "내 userId" 가 필요하다
const auth = useAuthStore()
const toast = useToastStore()

// 서버의 관계 코드 → 화면에 쓰는 이름 (다른 화면과 같은 표기)
const RELATION_LABEL = {
  overall: '종합',
  friend: '친구',
  romantic: '연인',
  family: '가족',
  colleague: '동료',
  other: '기타',
}

// 공개 대화 목록이 쓰는 관계 키 (convo.view 와 맞춘다)
const RELATION_KEY = {
  overall: 'all',
  friend: 'friend',
  romantic: 'lover',
  family: 'family',
  colleague: 'coworker',
  other: 'etc',
}

// 이름·닉네임·프로필 사진은 로그인한 내 정보를 쓴다 (GET /users/me)
const me = ref({ name: '', nickname: '', imageUrl: '' })

// ── 공개 설정 (GET /profile-shares/me) ────────
const loading = ref(true)
const loadError = ref('')
// 서버가 준 상대 경로 ('/u/123')
const sharePath = ref('')
/*
  [{ relationId, relationType, isPublic, hasProfile }]
  관계 목록·공개 여부·프로필 유무가 모두 여기서 온다.
  (예전에는 관계 6종과 공개 여부를 화면에 더미로 박아 뒀다)
*/
const relations = ref([])

async function loadSettings() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await getMyShareSettings()
    sharePath.value = data?.shareUrl ?? ''
    relations.value = data?.relations ?? []
    if (!activeId.value) activeId.value = relations.value[0]?.relationId ?? null
  } catch (error) {
    loadError.value = error?.message ?? '공유 설정을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    const info = await getMyInfo()
    if (info)
      me.value = { name: info.name, nickname: info.nickname, imageUrl: info.userImageUrl || '' }
  } catch {
    // 이름을 못 받아와도 아래 공개 설정은 그대로 쓸 수 있다
  }
  // 미리보기 오른쪽에 넣을 "내가 공개한 대화" (상대가 보는 것과 같은 목록)
  publicConvoStore.load(auth.userId)
  await loadSettings()
})

// ── 지금 고른 관계 ───────────────────────────
const activeId = ref(null)

/*
  관계 버튼 목록. 서버가 준 관계만 보여준다.
  key 는 relationId 문자열 — 눌렀을 때 그대로 서버에 넘길 수 있다.
*/
const views = computed(() =>
  relations.value.map((item) => ({
    key: String(item.relationId),
    relationId: item.relationId,
    label: RELATION_LABEL[item.relationType] ?? item.relationType,
    relationKey: RELATION_KEY[item.relationType] ?? 'etc',
    isPublic: item.isPublic,
    hasProfile: item.hasProfile,
  })),
)

const activeRelation = computed(
  () => views.value.find((item) => item.relationId === activeId.value) ?? null,
)

// 화면 문구에 쓰는 관계 이름 ('친구') 과 종합 여부
const relationLabel = computed(() => activeRelation.value?.label ?? '')
const isOverall = computed(() => activeRelation.value?.relationKey === 'all')

// 지금 관계가 공개 중인지 / 분석 결과가 있는지
const isPublic = computed(() => !!activeRelation.value?.isPublic)
const hasProfile = computed(() => !!activeRelation.value?.hasProfile)

// ── 공개 여부 저장 (PATCH /profile-shares/me) ──
const saving = ref(false)

/** 서버 응답으로 전체 상태를 갈아끼운다 (응답이 GET 과 같은 모양이다) */
function applySettings(data) {
  if (!data) return
  sharePath.value = data.shareUrl ?? sharePath.value
  relations.value = data.relations ?? relations.value
}

async function patchRelations(list, doneMessage) {
  if (saving.value || !list.length) return
  saving.value = true
  try {
    applySettings(await updateMyShareSettings(list))
    if (doneMessage) toast.show(doneMessage)
  } catch (error) {
    // 프로필이 없는 관계를 공개하려 하면 서버가 막는다
    toast.show(error?.message ?? '공개 설정을 바꾸지 못했어요.')
  } finally {
    saving.value = false
  }
}

function togglePublic() {
  const relation = activeRelation.value
  if (!relation) return
  // 분석 결과가 없는 관계는 공개할 수 없다 (서버도 거절한다)
  if (!relation.isPublic && !relation.hasProfile) {
    toast.show('이 관계는 아직 분석 결과가 없어 공개할 수 없어요')
    return
  }
  patchRelations([{ relationId: relation.relationId, isPublic: !relation.isPublic }])
}

// 공개 중인 관계 수 — 전체 토글 옆에 보여준다
const publicCount = computed(() => views.value.filter((item) => item.isPublic).length)
// 하나라도 공개 중이면 "전체 공개"가 켜진 상태로 본다
const anyPublic = computed(() => publicCount.value > 0)

/*
  전체 토글. 켤 때는 분석 결과가 있는 관계만 공개한다.
  (없는 관계까지 넣으면 서버가 요청 전체를 거절한다)
*/
function toggleAll() {
  if (anyPublic.value) {
    const list = views.value
      .filter((item) => item.isPublic)
      .map((item) => ({ relationId: item.relationId, isPublic: false }))
    patchRelations(list, '모든 관계를 비공개로 바꿨어요')
    return
  }
  const list = views.value
    .filter((item) => item.hasProfile)
    .map((item) => ({ relationId: item.relationId, isPublic: true }))
  if (!list.length) {
    toast.show('공개할 수 있는 분석 결과가 아직 없어요')
    return
  }
  patchRelations(list, '분석이 끝난 관계를 모두 공개했어요')
}

/*
  ── 미리보기 (상대가 보는 모습) ────────────────
  내 실제 프로필을 관계별로 받아온다. 관계마다 한 번만 받고 담아 둔다.
  (공개 프로필 API 는 비공개 관계를 안 주므로, 미리보기는 내 프로필 API 를 쓴다)
*/
const previews = ref({})

const EMPTY_PREVIEW = { headline: '', traitNote: '', axes: [], words: [] }

function toPreview(bundle) {
  const metrics = bundle?.spectrum?.metrics ?? []
  return {
    headline: bundle?.spectrum?.conversationType ?? '',
    traitNote: bundle?.spectrum?.conversationTypeIntro ?? '',
    axes: metrics.map((metric) => {
      const dominant = metric.tags?.find((tag) => tag.code === metric.dominantTag || tag.isDominant)
      return { label: metric.label, score: metric.score, type: dominant?.label ?? '' }
    }),
    words: toCloudWords(bundle?.wordHabits?.wordCount ?? []),
  }
}

async function loadPreview(relationId) {
  if (!relationId || previews.value[relationId]) return
  try {
    const bundle = await fetchProfileBundle(relationId, { withComparison: false })
    previews.value = { ...previews.value, [relationId]: toPreview(bundle) }
  } catch {
    // 분석 결과가 없으면 빈 미리보기를 둔다 (아래 안내 문구가 대신 뜬다)
    previews.value = { ...previews.value, [relationId]: EMPTY_PREVIEW }
  }
}

const view = computed(() => previews.value[activeId.value] ?? EMPTY_PREVIEW)

// 관계를 고르면 그 관계의 미리보기를 받아온다
watch(activeId, (id) => loadPreview(id), { immediate: true })

// 종합은 전부, 관계 보기는 그 관계로 공개한 대화만
const visibleConvos = computed(() => {
  const key = activeRelation.value?.relationKey
  if (!key || key === 'all') return publicConvoStore.convos
  return publicConvoStore.convos.filter((convo) => convo.view === key)
})

// 미리보기 안에서도 대화를 눌러 상세(8-4)를 볼 수 있다 — 상대가 보는 것과 같게
const picked = ref(null)
watch(activeId, () => {
  picked.value = null
})

// 상세를 열 때 그 대화의 메시지를 받아온다 (목록 응답에는 메시지가 없다)
async function openConvo(convo) {
  picked.value = convo
  await publicConvoStore.loadMessages(convo)
}

/*
  공개 내리기 — 이 화면이 바로 "무엇이 공개 중인지" 관리하는 곳이라
  여기서도 내릴 수 있게 둔다 (내 프로필 아래 목록과 같은 스토어·같은 부품).
*/
async function removeConvo(convo) {
  if (picked.value?.id === convo.id) picked.value = null

  const failed = await publicConvoStore.remove(convo.id)
  toast.show(failed || '공개를 내렸어요.')
}

// ── 공유 링크 ────────────────────────────────
// 서버가 준 상대 경로(/u/123) 앞에 지금 접속한 주소를 붙인다
const shareUrl = computed(() => {
  const base = typeof window !== 'undefined' ? window.location.origin : 'https://datame.app'
  return sharePath.value ? `${base}${sharePath.value}` : ''
})

const linkRef = ref(null)
// '' | 'copied' | 'selected'
const copyState = ref('')
let copyTimer = null

const copyLabel = computed(() => {
  if (copyState.value === 'copied') return '복사됨'
  if (copyState.value === 'selected') return '직접 복사'
  return '링크 복사'
})

function flash(state) {
  copyState.value = state
  clearTimeout(copyTimer)
  copyTimer = setTimeout(() => (copyState.value = ''), 1600)
}

/*
  clipboard.writeText 는 창이 활성 상태가 아니면 거부된다.
  그때 아무 반응이 없으면 눌러도 먹지 않는 버튼처럼 보이므로,
  주소를 선택해 두어 Ctrl+C 로 바로 복사할 수 있게 한다.
*/
function selectLink() {
  const node = linkRef.value
  if (!node) return
  const range = document.createRange()
  range.selectNodeContents(node)
  const selection = window.getSelection()
  selection?.removeAllRanges()
  selection?.addRange(range)
}

async function copyLink() {
  try {
    await navigator.clipboard.writeText(shareUrl.value)
    flash('copied')
  } catch {
    selectLink()
    flash('selected')
  }
}
onBeforeUnmount(() => clearTimeout(copyTimer))
</script>

<template>
  <div class="page">
    <div class="container">
      <header class="title-block">
        <p class="eyebrow">프로필 공유</p>
        <h1 class="title">내 프로필 공유 설정</h1>
        <p class="lead">
          어느 관계로 보여줄지 고르면, 상대가 보게 되는 화면이 아래에 그대로 나타나요.
        </p>
      </header>

      <p v-if="loading" class="notice">공유 설정을 불러오는 중이에요…</p>
      <p v-else-if="loadError" class="notice error">{{ loadError }}</p>

      <!-- 여기서 고르는 건 관계뿐 (시안 Seg · SegTab 자리) -->
      <div v-else class="relations">
        <div class="seg" role="tablist" aria-label="공유할 관계">
          <!-- 비공개인 관계는 미리보기처럼 색이 연해진다 -->
          <button
            v-for="item in views"
            :key="item.key"
            type="button"
            role="tab"
            class="seg-tab"
            :class="{ active: activeId === item.relationId, off: !item.isPublic }"
            :aria-selected="activeId === item.relationId"
            :title="
              item.hasProfile
                ? `${item.label} ${item.isPublic ? '공개 중' : '비공개'}`
                : `${item.label} 관계는 아직 분석 결과가 없어요`
            "
            @click="activeId = item.relationId"
          >
            {{ item.label }}
            <span v-if="!item.isPublic" class="sr-only">비공개</span>
          </button>
        </div>

        <!-- 하나하나 끄지 않아도 되게 전체 토글을 둔다 -->
        <div class="all-row">
          <span class="all-count">{{ views.length }}개 관계 중 {{ publicCount }}개 공개 중</span>
          <span class="all-toggle">
            <span class="toggle-label" :class="{ on: anyPublic }">
              {{ anyPublic ? '전체 공개' : '모두 비공개' }}
            </span>
            <button
              type="button"
              class="switch"
              :class="{ on: anyPublic }"
              role="switch"
              :aria-checked="anyPublic"
              aria-label="모든 관계 공개"
              @click="toggleAll"
            >
              <span class="knob" />
            </button>
          </span>
        </div>
      </div>

      <!--
        미리보기 — 8-2 친구 공개 프로필과 같은 두 박스 구성.
        상대가 내 프로필을 열었을 때 보게 되는 화면 그대로다.
      -->
      <section v-if="!loading && !loadError" class="preview" :class="{ off: !isPublic }">
        <header class="preview-head">
          <div class="preview-titles">
            <p class="preview-tag">미리보기</p>
            <p class="preview-note">
              {{
                !hasProfile
                  ? `${relationLabel} 관계는 아직 분석 결과가 없어 공개할 수 없어요.`
                  : isPublic
                    ? `상대가 ${isOverall ? '' : relationLabel + ' 관계로 '}내 프로필을 열면 이렇게 보여요.`
                    : `${relationLabel} 관계는 비공개예요. 링크를 가진 사람도 볼 수 없어요.`
              }}
            </p>
          </div>

          <!-- 공개 여부는 관계마다 따로 정한다 (시안 ToggleRow 자리) -->
          <div class="toggle">
            <span class="toggle-label" :class="{ on: isPublic }">
              {{ relationLabel }} {{ isPublic ? '공개' : '비공개' }}
            </span>
            <!-- 분석 결과가 없는 관계는 켤 수 없다 (서버도 거절한다) -->
            <button
              type="button"
              class="switch"
              :class="{ on: isPublic }"
              role="switch"
              :aria-checked="isPublic"
              :disabled="saving || (!isPublic && !hasProfile)"
              :aria-label="`${relationLabel} 관계 공개`"
              @click="togglePublic"
            >
              <span class="knob" />
            </button>
          </div>
        </header>

        <div class="two-box">
          <FriendProfileCard
            class="profile"
            :name="me.name"
            :image-url="me.imageUrl"
            :nickname="me.nickname"
            :badge="isOverall ? '' : relationLabel"
            :view="view"
          />

          <PublicConvoList
            class="convo-panel"
            :name="me.name"
            :convos="visibleConvos"
            :view-label="isOverall ? '' : relationLabel"
            :loading="publicConvoStore.loading"
            :error="publicConvoStore.error"
            deletable
            @open="openConvo"
            @remove="removeConvo"
          />
        </div>
      </section>

      <!--
        시안 LinkBox (#f5f5f5)
        주소는 하나다 (서버가 준 /u/{userId}). 관계마다 다른 게 아니라,
        이 주소로 들어온 사람에게 "공개 중인 관계들"만 보인다.
      -->
      <section v-if="!loading && !loadError" class="share">
        <div class="link-box" :class="{ off: !anyPublic }">
          <span ref="linkRef" class="link">{{ shareUrl || '주소를 불러오지 못했어요' }}</span>
          <button type="button" class="copy" :disabled="!anyPublic || !shareUrl" @click="copyLink">
            {{ copyLabel }}
          </button>
        </div>
        <p class="share-note">
          {{
            anyPublic
              ? `이 주소로 들어오면 공개 중인 ${publicCount}개 관계를 볼 수 있어요.`
              : '지금은 모두 비공개예요. 주소를 알아도 아무것도 보이지 않아요.'
          }}
        </p>
      </section>
    </div>

    <!-- 8-4. 공개 대화 상세 — 상대가 보는 것과 같게 미리보기 안에서도 열린다 -->
    <PublicConvoDetail
      :convo="picked"
      :name="me.name"
      :relation="isOverall ? '종합' : relationLabel"
      ai-label="내 AI"
      @close="picked = null"
    />
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding-bottom: 64px;
}

/* 미리보기가 8-2 와 같은 격자를 쓰므로 컨테이너도 같은 1024 */
.container {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: min(1024px, 100% - 48px);
  padding: 40px 0 0;
}

.title-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  text-align: center;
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
  line-height: 20px;
  color: var(--dm-text-muted);
}

/* ── 관계 고르기 (시안 Seg #f2f2f2) ─────────── */
/* 불러오는 중 · 실패 안내 */
.notice {
  padding: 24px 0;
  font-size: 14px;
  line-height: 21px;
  color: var(--dm-text-muted);
}
.notice.error {
  color: var(--dm-red-62);
}

.relations {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  margin-top: 24px;
}
.seg {
  display: flex;
  gap: 2px;
  padding: 4px;
  border-radius: 12px;
  background: var(--dm-surface-violet-12);
}
.seg-tab {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 9px 16px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.24s ease,
    color 0.24s ease,
    opacity 0.24s ease;
}
.seg-tab:hover:not(.active) {
  color: var(--dm-brand-purple);
}
.seg-tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
}
/* 비공개인 관계는 미리보기와 같은 방식으로 연해진다 */
.seg-tab.off {
  opacity: 0.45;
}

/* ── 전체 공개 토글 ────────────────────────── */
.all-row {
  display: flex;
  align-items: center;
  gap: 14px;
}
.all-count {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.all-toggle {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* 화면에는 안 보이고 스크린리더만 읽는 글 */
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

/* ── 미리보기 틀 ───────────────────────────── */
.preview {
  display: flex;
  flex-direction: column;
  gap: 12px;
  width: 100%;
  margin-top: 20px;
  padding: 20px;
  /* 미리보기라는 걸 알 수 있게 점선 테두리를 둘렀다 */
  border: 1px dashed var(--dm-border-violet-50);
  border-radius: 20px;
  background: var(--dm-surface-violet-8);
  transition: opacity 0.24s ease;
}
/* 공개를 끄면 미리보기를 흐리게 (상대에게 보이지 않는 상태) */
.preview.off {
  opacity: 0.45;
}
/* 왼쪽에 안내, 오른쪽 위에 관계별 공개 토글 */
.preview-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.preview-titles {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 10px;
}
.preview-tag {
  flex-shrink: 0;
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--dm-surface-violet-18);
  font-size: 11px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  letter-spacing: 0.5px;
  color: var(--dm-brand-purple);
}
.preview-note {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 8-2 와 같은 폭 비율 (Column 560 : Modal 640) */
.two-box {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}
.profile {
  flex: 560 1 0;
  min-width: 0;
}
.convo-panel {
  flex: 640 1 0;
  min-width: 0;
}

/* ── 미리보기 오른쪽 위 공개 토글 ──────────── */
.toggle {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 10px;
}
.toggle-label {
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
  white-space: nowrap;
  transition: color 0.24s ease;
}
.toggle-label.on {
  color: var(--dm-brand-purple);
}

.switch {
  flex-shrink: 0;
  position: relative;
  width: 44px;
  height: 26px;
  padding: 0;
  border: none;
  border-radius: 999px;
  background: var(--dm-surface-violet-18);
  cursor: pointer;
  transition: background 0.24s ease;
}
.switch.on {
  background: var(--dm-gradient-brand);
}
.knob {
  position: absolute;
  top: 3px;
  left: 3px;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 3px rgba(47, 37, 74, 0.24);
  transition: transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}
.switch.on .knob {
  transform: translateX(18px);
}

/* ── 링크 ─────────────────────────────────── */
.share {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
  margin-top: 16px;
}
.share-note {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

/* 시안 LinkBox (#f5f5f5) */
.link-box {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 12px 12px 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  transition: opacity 0.24s ease;
}
.link-box.off {
  opacity: 0.5;
}
.link {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.copy {
  flex-shrink: 0;
  padding: 9px 14px;
  border: none;
  border-radius: 8px;
  background: var(--dm-gradient-brand);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: #fff;
  white-space: nowrap;
  cursor: pointer;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    filter 0.24s ease;
}
.copy:hover:not(:disabled) {
  transform: translateY(-1px);
  filter: brightness(0.95) saturate(1.1);
}
.copy:disabled {
  cursor: not-allowed;
}

@media (prefers-reduced-motion: reduce) {
  .seg-tab,
  .switch,
  .knob,
  .copy,
  .link-box,
  .preview,
  .toggle-label {
    transition: none;
  }
  .copy:hover {
    transform: none;
  }
}

/* 좁아지면 미리보기 두 박스를 위아래로 쌓는다 (8-2 와 같은 기준) */
@media (max-width: 1000px) {
  .two-box {
    flex-direction: column;
  }
  .profile,
  .convo-panel {
    flex: 1 1 auto;
    width: 100%;
  }
  .seg {
    flex-wrap: wrap;
    justify-content: center;
  }
}
@media (max-width: 560px) {
  /* 좁으면 토글을 안내문 아래로 내린다 */
  .preview-head {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
