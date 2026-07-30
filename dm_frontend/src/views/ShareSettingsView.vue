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

  ⚠️ 값은 모두 더미다. base(종합)에 관계별 덮어쓰기를 얹는 방식은 8-2 와 같다.
-->
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import FriendProfileCard from '@/components/friend/FriendProfileCard.vue'
import PublicConvoList from '@/components/friend/PublicConvoList.vue'
import PublicConvoDetail from '@/components/friend/PublicConvoDetail.vue'

const me = {
  name: '홍길동',
  completion: 68,
  messages: '12,480',
  base: {
    headline: '답장은 진심인 고양이형',
    traitNote: '먼저 말을 꺼내는 건 조심스럽지만, 대화를 시작하면 오래 들어주는 편이에요.',
    traits: ['경청', '차분함', '진심'],
    axes: [
      { label: '공감 반응', score: 81 },
      { label: '표현 풍부도', score: 75 },
      { label: '답장 속도', score: 43 },
    ],
    role: '조용한 분위기 메이커',
    roleNote: '대화를 주도하기보다 상대의 감정을 살피고 자연스럽게 분위기를 이어가요.',
  },
}

// 공개할 수 있는 관계 (5-1 내 프로필의 관계 탭과 같은 여섯 가지)
const views = [
  { key: 'all', label: '종합' },
  {
    key: 'friend',
    label: '친구',
    headline: '조용한 분위기 메이커',
    traitNote: '친구와 있을 때는 농담이 늘고 답장도 빨라져요.',
    traits: ['유머', '맞장구', '빠른 답장'],
    axes: [
      { label: '공감 반응', score: 84 },
      { label: '표현 풍부도', score: 80 },
      { label: '답장 속도', score: 58 },
    ],
    role: '먼저 농담을 던지는 사람',
    roleNote: '무거워진 분위기를 장난으로 한 번 풀고 넘어가요.',
  },
  {
    key: 'lover',
    label: '연인',
    headline: '표현이 풍부해지는 사람',
    traitNote: '연인과의 대화에서는 감정을 그대로 말하는 편이에요.',
    traits: ['표현', '다정함', '자주 연락'],
    axes: [
      { label: '공감 반응', score: 88 },
      { label: '표현 풍부도', score: 90 },
      { label: '답장 속도', score: 66 },
    ],
    role: '마음을 먼저 말하는 사람',
    roleNote: '돌려 말하지 않고 느낀 그대로 전하는 편이에요.',
  },
  {
    key: 'family',
    label: '가족',
    headline: '느긋하게 챙기는 사람',
    traitNote: '답장은 느긋하지만 필요한 이야기는 꼭 짚어요.',
    traits: ['담백함', '챙김', '느긋함'],
    axes: [
      { label: '공감 반응', score: 70 },
      { label: '표현 풍부도', score: 58 },
      { label: '답장 속도', score: 31 },
    ],
    role: '뒤에서 챙기는 사람',
    roleNote: '말로 표현하기보다 필요한 걸 미리 준비해 둬요.',
  },
  {
    key: 'coworker',
    label: '동료',
    headline: '말이 간결해지는 사람',
    traitNote: '일 이야기에서는 결론부터 짧게 말해요.',
    traits: ['간결함', '정확함', '빠른 확인'],
    axes: [
      { label: '공감 반응', score: 62 },
      { label: '표현 풍부도', score: 45 },
      { label: '답장 속도', score: 72 },
    ],
    role: '진행을 챙기는 사람',
    roleNote: '빠뜨린 게 없는지 마지막에 한 번 더 확인해요.',
  },
  {
    key: 'etc',
    label: '기타',
    headline: '상황에 맞추는 사람',
    traitNote: '관계에 따라 말투가 조금씩 달라져요.',
    traits: ['적응', '관찰', '조율'],
    axes: [
      { label: '공감 반응', score: 72 },
      { label: '표현 풍부도', score: 64 },
      { label: '답장 속도', score: 50 },
    ],
    role: '분위기를 살피는 사람',
    roleNote: '상대의 속도에 맞춰 말의 양을 조절해요.',
  },
]

// 내가 공개한 대화 (view = 어느 관계로 공개했는지)
const convos = [
  {
    id: 1,
    view: 'friend',
    icon: '💬',
    tone: 'mint',
    kind: '감정',
    title: '먼저 안부를 물은 대화',
    time: '방금',
    desc: '오래 연락이 없던 사이에 용건 없이 먼저 안부를 물으며 대화를 다시 이었어요.',
    tags: ['안부', '분위기 조율'],
    messages: [
      { me: true, text: '오랜만이다. 요즘 어떻게 지내?', at: '10:12' },
      { me: false, text: '나야 뭐 비슷해. 너는?', at: '10:20' },
      { me: true, text: '나도 비슷해. 그냥 한 번 물어보고 싶었어.', at: '10:21' },
    ],
  },
  {
    id: 2,
    view: 'friend',
    icon: '📊',
    tone: 'blue',
    kind: '관계',
    title: '끝까지 들어준 대화',
    time: '어제',
    desc: '상대가 말을 꺼내기까지 오래 걸렸는데도 중간에 끊지 않고 끝까지 들었어요.',
    tags: ['경청', '기다림'],
    messages: [
      { me: false, text: '이거 말할까 말까 며칠 고민했어.', at: '22:02' },
      { me: true, text: '천천히 말해. 끊지 않고 들을게.', at: '22:03' },
      { me: false, text: '고맙다. 말하니까 좀 가볍네.', at: '22:15' },
    ],
  },
  {
    id: 3,
    view: 'coworker',
    icon: '👀',
    tone: 'violet',
    kind: '습관',
    title: '결론부터 말한 대화',
    time: '2일 전',
    desc: '일 이야기에서는 배경 설명을 줄이고 결론과 다음 할 일을 먼저 정리했어요.',
    tags: ['간결함', '확인'],
    messages: [
      { me: true, text: '결론만 먼저요. 이번 건은 다음 주로 미루는 게 맞습니다.', at: '14:02' },
      { me: false, text: '이유는요?', at: '14:03' },
      {
        me: true,
        text: '검토가 하루 더 필요해서요. 일정은 제가 다시 잡아 공유할게요.',
        at: '14:05',
      },
    ],
  },
  {
    id: 4,
    view: 'family',
    icon: '💬',
    tone: 'warm',
    kind: '감정',
    title: '말없이 챙긴 흔적',
    time: '지난주',
    desc: '별말 없이 필요한 걸 미리 준비해 두고 나중에 짧게 알려준 대화예요.',
    tags: ['챙김', '담백함'],
    messages: [
      { me: true, text: '그거 미리 챙겨뒀어요.', at: '08:12' },
      { me: false, text: '어? 말도 없이 언제 했어.', at: '08:20' },
      { me: true, text: '어차피 필요할 것 같아서요.', at: '08:21' },
    ],
  },
]

const activeView = ref('all')

// base(종합) 위에 고른 관계의 값만 덮어쓴다 (8-2 와 같은 방식)
const view = computed(() => {
  const picked = views.find((item) => item.key === activeView.value)
  return { ...me.base, ...picked }
})

// 종합은 전부, 관계 보기는 그 관계로 공개한 대화만
const visibleConvos = computed(() =>
  activeView.value === 'all' ? convos : convos.filter((convo) => convo.view === activeView.value),
)

// 미리보기 안에서도 대화를 눌러 상세(8-4)를 볼 수 있다 — 상대가 보는 것과 같게
const picked = ref(null)
watch(activeView, () => {
  picked.value = null
})

// ── 공유 링크 ────────────────────────────────
const shareUrl = computed(() => {
  const base = typeof window !== 'undefined' ? window.location.origin : 'https://datame.app'
  const suffix = activeView.value === 'all' ? '' : `?as=${activeView.value}`
  // ⚠️ 더미 주소다 (실제 공개 프로필 주소는 백엔드가 발급한다)
  return `${base}/u/honggildong${suffix}`
})

/*
  공개 여부는 관계마다 따로 정한다.
  ⚠️ 초기값은 더미다 — 연인·기타를 비공개로 둬서 관계마다 다르다는 게 보이게 했다.
*/
const publicByView = ref({
  all: true,
  friend: true,
  lover: false,
  family: true,
  coworker: true,
  etc: false,
})

const isPublic = computed(() => publicByView.value[activeView.value])
function togglePublic() {
  publicByView.value[activeView.value] = !publicByView.value[activeView.value]
}

// 공개 중인 관계 수 — 전체 토글 옆에 보여준다
const publicCount = computed(() => views.filter((item) => publicByView.value[item.key]).length)
// 하나라도 공개 중이면 "전체 공개"가 켜진 상태로 본다 (미리보기 스위치와 방향이 같다)
const anyPublic = computed(() => publicCount.value > 0)

/*
  전체 토글을 끄면 모든 관계가 비공개가 된다.
  다시 켤 때 무엇을 켜야 할지 알 수 없으므로, 끌 때의 상태를 기억해 두고 되돌린다.
*/
let savedStates = null
function toggleAll() {
  if (anyPublic.value) {
    savedStates = { ...publicByView.value }
    publicByView.value = Object.fromEntries(views.map((item) => [item.key, false]))
  } else {
    publicByView.value = savedStates
      ? { ...savedStates }
      : Object.fromEntries(views.map((item) => [item.key, true]))
    savedStates = null
  }
}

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

      <!-- 여기서 고르는 건 관계뿐 (시안 Seg · SegTab 자리) -->
      <div class="relations">
        <div class="seg" role="tablist" aria-label="공유할 관계">
          <!-- 비공개인 관계는 미리보기처럼 색이 연해진다 -->
          <button
            v-for="item in views"
            :key="item.key"
            type="button"
            role="tab"
            class="seg-tab"
            :class="{ active: activeView === item.key, off: !publicByView[item.key] }"
            :aria-selected="activeView === item.key"
            :title="publicByView[item.key] ? `${item.label} 공개 중` : `${item.label} 비공개`"
            @click="activeView = item.key"
          >
            {{ item.label }}
            <span v-if="!publicByView[item.key]" class="sr-only">비공개</span>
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
      <section class="preview" :class="{ off: !isPublic }">
        <header class="preview-head">
          <div class="preview-titles">
            <p class="preview-tag">미리보기</p>
            <p class="preview-note">
              {{
                isPublic
                  ? `상대가 ${activeView === 'all' ? '' : view.label + ' 관계로 '}내 프로필을 열면 이렇게 보여요.`
                  : `${view.label} 관계는 비공개예요. 링크를 가진 사람도 볼 수 없어요.`
              }}
            </p>
          </div>

          <!-- 공개 여부는 관계마다 따로 정한다 (시안 ToggleRow 자리) -->
          <div class="toggle">
            <span class="toggle-label" :class="{ on: isPublic }">
              {{ view.label }} {{ isPublic ? '공개' : '비공개' }}
            </span>
            <button
              type="button"
              class="switch"
              :class="{ on: isPublic }"
              role="switch"
              :aria-checked="isPublic"
              :aria-label="`${view.label} 관계 공개`"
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
            :badge="activeView === 'all' ? '' : view.label"
            :completion="me.completion"
            :messages="me.messages"
            :view="view"
          />

          <PublicConvoList
            class="convo-panel"
            :name="me.name"
            :convos="visibleConvos"
            :view-label="activeView === 'all' ? '' : view.label"
            @open="picked = $event"
          />
        </div>
      </section>

      <!-- 시안 LinkBox (#f5f5f5) — 관계마다 주소가 다르다 -->
      <section class="share">
        <div class="link-box" :class="{ off: !isPublic }">
          <span ref="linkRef" class="link">{{ shareUrl }}</span>
          <button type="button" class="copy" :disabled="!isPublic" @click="copyLink">
            {{ copyLabel }}
          </button>
        </div>
        <p class="share-note">
          {{
            isPublic
              ? '이 주소로 들어오면 위 미리보기와 같은 화면을 봐요.'
              : '비공개인 관계는 주소를 알아도 열리지 않아요.'
          }}
        </p>
      </section>
    </div>

    <!-- 8-4. 공개 대화 상세 — 상대가 보는 것과 같게 미리보기 안에서도 열린다 -->
    <PublicConvoDetail
      :convo="picked"
      :name="me.name"
      :relation="activeView === 'all' ? '종합' : view.label"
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
