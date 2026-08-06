<!--
  ProfileView = 내 프로필 페이지 ('/profile')
  Figma: 5-1-a. 프로필(종합) = 231:1115 / 5-1. 내 프로필 = 231:726

  두 시안은 사실 한 화면의 두 상태다.
    · 종합  → "말습관 상세" 가 혼자 전체 폭
    · 관계  → 왼쪽에 "OO인 나" 가 생기고 말습관 상세가 그만큼 좁아진다
  그래서 화면 하나로 만들고 탭으로 상태를 바꾼다.

  ⚠️ 시안 값이 1.3672배로 확대돼 있어 ÷1.3672 한 값으로 옮겼다.
     (Inner 1400 → 1024, 본문 1334.375 → 976 — 4-3 화면과 같은 격자)

  관계별 데이터는 profile-controller 에서 받아온다. 탭을 누를 때 그 관계의
  spectrum / word-habits / comparison 을 한 번 받아 캐시한다.
  분석 전이라 서버가 404 를 주면 더미 대신 안내 문구를 보여준다.

  관계를 바꾸면 육각형 점수 · 관계인 나 막대 · AI 한마디 · 단어 사용 횟수가 함께 바뀐다.
  육각형은 SVG 라 CSS 로 보간되지 않으므로 점수를 직접 굴려 부드럽게 잇는다 (5-2 와 같은 방식).
-->
<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchRelations } from '@/api/analysis'
import { fetchProfileBundleAt } from '@/api/profile'
import { getMyInfo } from '@/api/user'
import ProfileIdentityCard from '@/components/profile/ProfileIdentityCard.vue'
import RelationTabs from '@/components/profile/RelationTabs.vue'
import SpectrumCard from '@/components/review/SpectrumCard.vue'
import FriendCompareCard from '@/components/review/FriendCompareCard.vue'
import WordHabitCard from '@/components/review/WordHabitCard.vue'
import PublicConvoList from '@/components/friend/PublicConvoList.vue'
import PublicConvoDetail from '@/components/friend/PublicConvoDetail.vue'
import { usePublicConvoStore } from '@/stores/publicConvos'
import { useAuthStore } from '@/stores/auth'
import { subjectParticle } from '@/utils/korean'

/*
  탭은 서버(GET /relation)가 주는 관계 목록으로 만든다.
  응답의 relationType 은 friend / romantic 같은 영문 코드라
  화면에서 쓰던 key 와 우리말 라벨로 옮긴다.
  (key 는 아래 "내가 공개한 대화" 필터가 계속 쓰므로 기존 이름을 유지한다)
*/
const RELATION_VIEW = {
  overall: { key: 'all', label: '종합' },
  friend: { key: 'friend', label: '친구' },
  romantic: { key: 'lover', label: '연인' },
  family: { key: 'family', label: '가족' },
  colleague: { key: 'coworker', label: '동료' },
  other: { key: 'etc', label: '기타' },
}

// 관계 목록을 받기 전에도 탭 자리가 비지 않도록 종합만 먼저 둔다
const tabs = ref([{ key: 'all', label: '종합' }])

/*
  고른 관계를 주소에 남긴다 (/profile?relation=friend).
  상세 화면에 들어갔다 뒤로 나와도 보던 관계가 그대로 유지되고,
  주소를 그대로 열어도 같은 화면이 나온다.
*/
const VALID_KEYS = new Set(Object.values(RELATION_VIEW).map((item) => item.key))

const route = useRoute()
const router = useRouter()
// 공개 대화를 받아올 때 "내 userId" 가 필요하다 (로그인 때 받아둔 값)
const auth = useAuthStore()

/*
  ?snapshot=152 로 들어오면 그 시점의 기록을 보여준다 (이전 기록 화면에서 넘어온 경우).
  없으면 지금 프로필이다. 화면 구성은 같고 어느 데이터를 받아오는지만 달라진다.
*/
const snapshotId = computed(() => Number(route.query.snapshot) || null)
const snapshotAt = ref(null)

const snapshotDate = computed(() => {
  if (!snapshotAt.value) return ''
  const at = new Date(snapshotAt.value)
  if (Number.isNaN(at.getTime())) return ''
  const month = String(at.getMonth() + 1).padStart(2, '0')
  const day = String(at.getDate()).padStart(2, '0')
  return `${at.getFullYear()}.${month}.${day}`
})

const activeTab = ref(VALID_KEYS.has(route.query.relation) ? String(route.query.relation) : 'all')

// 탭을 누를 때마다 히스토리를 쌓지 않도록 replace 로 주소만 갈아끼운다
watch(activeTab, (key) => {
  if (route.query.relation === key) return
  router.replace({ query: { ...route.query, relation: key } })
})
const isAll = computed(() => activeTab.value === 'all')

// ── 종합 상태 데이터 ──────────────────────────────
// 16개 단어 (시안 231:1294). x/y 는 구름 상자 기준 중심 위치(%)
const allWords = [
  { text: '근데', count: 1240, size: 44, x: 14, y: 16, bold: true },
  { text: '진짜', count: 986, size: 38, x: 40, y: 13, bold: true },
  { text: '좋겠습니다', count: 754, size: 26, x: 72, y: 17.3, bold: true },
  { text: '아니', count: 621, size: 20, x: 6, y: 51.4, bold: true },
  { text: '할인', count: 610, size: 22, x: 90, y: 26, bold: true },
  { text: 'ㅋㅋ', count: 543, size: 24, x: 26, y: 47.6, bold: true },
  { text: '다양한', count: 400, size: 20, x: 53, y: 51.4, bold: true },
  { text: '약간', count: 390, size: 19, x: 83, y: 54.5, bold: true },
  { text: '오늘', count: 305, size: 15, x: 14, y: 79.3, bold: false },
  { text: '그냥', count: 280, size: 14, x: 33, y: 77.5, bold: false },
  { text: '맞아', count: 250, size: 13, x: 47, y: 82.6, bold: false },
  { text: '진심', count: 220, size: 13, x: 62, y: 79.6, bold: false },
  { text: '완전', count: 200, size: 12, x: 75, y: 82.9, bold: false },
  { text: '그럼', count: 190, size: 12, x: 5, y: 27.9, bold: false },
  { text: '쿠폰', count: 150, size: 11, x: 92, y: 78, bold: false },
  { text: '근처', count: 130, size: 11, x: 60, y: 30, bold: false },
]

// ── 관계 상태 데이터 (시안 231:1090 — 7개 단어) ──
const relationWords = [
  { text: '근데', count: 1240, size: 30, x: 61.9, y: 22.8, bold: true },
  { text: '진짜', count: 986, size: 24, x: 23.9, y: 49.3, bold: true },
  { text: '약간', count: 754, size: 18, x: 80, y: 57.8, bold: true },
  { text: '아니', count: 621, size: 16, x: 19.9, y: 18.2, bold: true },
  { text: 'ㅋㅋ', count: 543, size: 15, x: 55, y: 81.5, bold: true },
  { text: '오늘', count: 305, size: 12, x: 9.9, y: 82.3, bold: false },
  { text: '그냥', count: 280, size: 11, x: 85, y: 17.4, bold: false },
]

/*
  육각형 6개 축 (순서가 꼭짓점 순서 — 12시부터 시계 방향)
  color 는 관계인 나 막대에 쓰는 --dm-brand-* 토큰 이름.
*/
// key 는 서버 지표 코드(ConversationStyleMetric)와 같다.
// 순서와 색은 시안이 정한 것이라 화면에 남겨둔다 (라벨은 서버 값을 우선 쓴다).
const axes = [
  { key: 'STABLE_RELATIONSHIP', label: '관계 안정성', color: 'violet' },
  { key: 'PREFERENCE_ENERGY', label: '성향 에너지', color: 'mint' },
  { key: 'REACTION', label: '공감 반응', color: 'coral' },
  { key: 'REPLY_SPEED', label: '답장 속도', color: 'violet' },
  { key: 'PARTICIPATION_RATE', label: '대화 참여도', color: 'mint' },
  { key: 'EXPRESSION', label: '표현 풍부도', color: 'coral' },
]

const EMPTY_SCORES = Object.fromEntries(axes.map((axis) => [axis.key, 0]))

// spectrum 응답의 metrics 배열을 { 지표코드: 점수 } 로 바꾼다
function toScores(spectrum) {
  if (!spectrum) return { ...EMPTY_SCORES }
  const scores = { ...EMPTY_SCORES }
  for (const metric of spectrum.metrics ?? []) {
    if (metric.code in scores) scores[metric.code] = metric.score
  }
  return scores
}

/*
  관계별 데이터는 탭을 누를 때 서버에서 받아 캐시한다.
  아직 분석이 끝나지 않은 사용자는 서버가 404 를 주므로 hasProfile 이 false 가
  되고, 화면은 더미 대신 안내 문구를 보여준다.
*/
const profiles = ref({})
const loading = ref(false)
const loadError = ref('')

// 세 응답(spectrum / word-habits / comparison)을 화면이 쓰기 좋은 형태로 합친다
function toViewModel(bundle, label) {
  const { spectrum, wordHabits, comparison } = bundle
  // 유형 이름·소개는 어느 응답에나 들어 있어 먼저 온 것을 쓴다
  const summarySource = spectrum ?? comparison

  return {
    name: label,
    hasProfile: Boolean(spectrum || wordHabits || comparison),
    scores: toScores(spectrum),
    spectrumMetrics: spectrum?.metrics ?? [],
    metricLabels: Object.fromEntries((spectrum?.metrics ?? []).map((m) => [m.code, m.label])),
    comment: {
      title: summarySource?.conversationType ?? '',
      description: summarySource?.conversationTypeIntro ?? '',
    },
    wordCount: wordHabits?.wordCount ?? [],
    wordAnalysis: wordHabits?.wordAnalysis ?? null,
    comparison,
    // "관계인 나" 카드 한 줄 요약 — 종합과 가장 크게 차이 나는 축의 문장을 쓴다
    summary: pickBiggestInsight(comparison),
  }
}

/*
  상세 화면 링크. 과거 기록을 보고 있으면 그 시점을 함께 넘겨,
  상세도 같은 시점의 값을 보여주게 한다.
*/
function detailLink(path, relationKey) {
  const query = new URLSearchParams({ relation: relationKey })
  if (snapshotId.value) query.set('snapshot', String(snapshotId.value))
  return `${path}?${query}`
}

function pickBiggestInsight(comparison) {
  const metrics = comparison?.metrics ?? []
  if (!metrics.length) return ''

  const biggest = metrics.reduce((best, metric) =>
    Math.abs(metric.difference) > Math.abs(best.difference) ? metric : best,
  )
  return biggest.insight ?? ''
}

async function loadTab(key) {
  if (profiles.value[key]) return
  const tab = tabs.value.find((item) => item.key === key)
  if (!tab?.relationId) return

  loading.value = true
  loadError.value = ''
  try {
    // 종합 탭은 비교 대상이 자기 자신이라 comparison 을 부르지 않는다
    const bundle = await fetchProfileBundleAt(tab.relationId, {
      snapshotProfileId: snapshotId.value,
      withComparison: key !== 'all',
    })
    if (bundle.snapshotAt) snapshotAt.value = bundle.snapshotAt
    profiles.value = { ...profiles.value, [key]: toViewModel(bundle, tab.label) }
  } catch (error) {
    loadError.value = error?.message ?? '프로필을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

/*
  로그인한 사람의 이름·닉네임 (GET /users/me).
  프로필 화면 곳곳에서 "내 이름"으로 쓰이므로 여기서 한 번만 받아 내려준다.
*/
const me = ref({ name: '', nickname: '', userImageUrl: '' })

onMounted(async () => {
  try {
    me.value = (await getMyInfo()) ?? me.value
  } catch {
    // 이름을 못 받아와도 아래 프로필 데이터는 그대로 보여준다
  }

  /*
    내가 공개한 대화 — 프로필 주인이 나이므로 내 userId 로 받는다.
    (/users/me 응답에는 userId 가 없어서 로그인 때 받아둔 값을 쓴다)
    실패해도 목록 안에서 안내하므로 위 프로필은 그대로 보여준다.
  */
  publicConvoStore.load(auth.userId)

  try {
    const list = await fetchRelations()
    tabs.value = (list ?? [])
      .map((item) => ({ ...RELATION_VIEW[item.relationType], relationId: item.relationId }))
      .filter((tab) => tab.key)
  } catch (error) {
    loadError.value = error?.message ?? '관계 목록을 불러오지 못했어요.'
    return
  }
  await loadTab(activeTab.value)
})

watch(activeTab, (key) => loadTab(key))

/*
  ⚠️ 받아온 값은 관계 키로만 담아 둔다. 그래서 시점이 바뀌면 비워야 한다.
     안 비우면 이런 일이 생긴다 (주소만 바뀌고 화면은 그대로라서)
       · 지금 프로필 → 과거 기록 : "이전 기록" 안내만 붙고 숫자는 지금 것
       · 과거 기록 → 지금 프로필 : 과거 숫자가 지금 것처럼 남는다
       · 3개월 전 → 1년 전       : 먼저 본 기록이 그대로 보인다
*/
watch(snapshotId, () => {
  profiles.value = {}
  snapshotAt.value = null
  loadTab(activeTab.value)
})

// 아직 못 받아왔을 때 쓰는 빈 값 (템플릿이 optional chaining 없이 읽을 수 있게)
const EMPTY_VIEW = {
  name: '종합',
  hasProfile: false,
  scores: { ...EMPTY_SCORES },
  spectrumMetrics: [],
  metricLabels: {},
  comment: { title: '', description: '' },
  wordCount: [],
  wordAnalysis: null,
  comparison: null,
  summary: '',
}

const current = computed(() => profiles.value[activeTab.value] ?? EMPTY_VIEW)

/*
  종합으로 돌아갈 때 카드를 바로 지우면 "빈 상자"가 줄어드는 것처럼 보인다.
  마지막으로 봤던 관계를 기억해 두고, 줄어드는 동안에도 내용을 그대로 유지한다.
*/
// 주소로 바로 들어온 관계도 기억해 둔다 (?relation=lover 로 열었을 때)
const lastRelation = ref(activeTab.value === 'all' ? 'friend' : activeTab.value)
watch(activeTab, (key) => {
  if (key !== 'all') lastRelation.value = key
})
const slotRelation = computed(() => profiles.value[lastRelation.value] ?? EMPTY_VIEW)

// 지금 보고 있는 관계의 값
const shownData = computed(() => current.value)

/*
  프로필 카드 맨 위 작은 글씨.
  과거 기록을 볼 때는 날짜를 앞에 붙여, 카드만 봐도 그때 것임을 알 수 있게 한다.
*/
const identityLabel = computed(() => {
  const base = `${shownData.value.name} 관계 프로필`
  if (!snapshotId.value) return base
  return snapshotDate.value ? `${snapshotDate.value} 기록 · ${base}` : `이전 기록 · ${base}`
})

/*
  관계를 바꿀 때 육각형이 툭 바뀌지 않게 점수를 보간한다.
  (SVG points 는 CSS 로 애니메이션되지 않아 직접 굴린다 — 5-2 와 같은 방식)
*/
const TWEEN_MS = 650
const shownScores = ref({ ...EMPTY_SCORES })
let frame = null
const reduceMotion =
  typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

watch(
  () => shownData.value.scores,
  (to) => {
    if (reduceMotion) {
      shownScores.value = { ...to }
      return
    }
    const from = { ...shownScores.value }
    const start = performance.now()
    cancelAnimationFrame(frame)
    const step = (stamp) => {
      const t = Math.min((stamp - start) / TWEEN_MS, 1)
      // easeInOutCubic
      const e = t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2
      const next = {}
      for (const key in to) next[key] = from[key] + (to[key] - from[key]) * e
      shownScores.value = next
      if (t < 1) frame = requestAnimationFrame(step)
    }
    frame = requestAnimationFrame(step)
  },
)
onBeforeUnmount(() => cancelAnimationFrame(frame))

// 라벨은 서버가 준 것을 우선 쓰고, 없으면 시안 라벨을 그대로 둔다
const metrics = computed(() =>
  axes.map((axis) => ({
    ...axis,
    label: current.value.metricLabels[axis.key] ?? axis.label,
    score: Math.round(shownScores.value[axis.key] ?? 0),
  })),
)

// 가장 높은 축을 요약 문구로 (관계를 바꾸면 함께 바뀐다)
const spectrumSummary = computed(() => {
  if (!current.value.hasProfile) return '분석이 끝나면 6개 축 점수가 나타나요'
  const top = metrics.value.reduce((best, m) => (m.score > best.score ? m : best))
  return `${top.label}${subjectParticle(top.label)} ${top.score}점으로 가장 높아요`
})

// 말습관 한 줄 요약 — 서버가 준 관찰 문장을 쓰고, 없으면 많이 쓴 단어로 만든다
const wordHabitSummary = computed(() => {
  const analysis = current.value.wordAnalysis
  if (analysis?.observation) return analysis.observation

  const top = current.value.wordCount.slice(0, 2).map((item) => `“${item.word}”`)
  return top.length ? `${top.join('와 ')}를 자주 써요` : '아직 분석된 말습관이 없어요'
})

/*
  관계인 나 — 왼쪽 연한 막대는 종합 점수, 오른쪽은 그 관계 점수.
  종합으로 돌아가는 동안에도 내용이 남아 있어야 하므로 lastRelation 을 따른다.
*/
// comparison 응답이 종합 점수와 관계 점수를 함께 주므로 그대로 옮긴다
const compareGroups = computed(() => {
  const metricsByCode = Object.fromEntries(
    (slotRelation.value.comparison?.metrics ?? []).map((metric) => [metric.code, metric]),
  )

  return axes.map((axis) => ({
    label: metricsByCode[axis.key]?.label ?? axis.label,
    color: axis.color,
    all: metricsByCode[axis.key]?.overallScore ?? 0,
    friend: metricsByCode[axis.key]?.relationScore ?? 0,
  }))
})

/*
  말습관 단어 — 서버가 준 단어를 시안의 배치 틀(위치·글자 크기)에 순서대로 채운다.
  종합은 16칸, 관계는 7칸이라 많이 쓴 단어부터 그만큼만 보여준다.
*/
const habitWords = computed(() => {
  const slots = isAll.value ? allWords : relationWords
  const words = current.value.wordCount

  return slots
    .map((slot, index) => {
      const word = words[index]
      return word ? { ...slot, text: word.word, count: word.count } : null
    })
    .filter(Boolean)
})

/*
  6개 축에 붙는 유형 — 축마다 서버가 고른 대표 태그(dominantTag)를 보여준다.
  선택 규칙(가장 높은 점수 / 50점 기준)은 서버가 이미 적용해서 내려준다.
*/
const types = computed(() =>
  axes.map((axis) => {
    const metric = current.value.spectrumMetrics.find((item) => item.code === axis.key)
    const dominant = metric?.tags?.find((tag) => tag.code === metric.dominantTag || tag.isDominant)

    return {
      label: dominant?.label ?? '',
      desc: dominant?.description ?? '',
    }
  }),
)

/*
  ── 맨 아래: 내가 공개한 대화 ─────────────────
  9번 공유 설정 화면과 같은 목록·상세 부품을 쓴다 (대화 데이터도 같은 스토어).
  위 관계 탭을 따라가서, 관계를 고르면 그 관계로 공개한 대화만 남는다.
*/
const publicConvoStore = usePublicConvoStore()

const visibleConvos = computed(() =>
  isAll.value
    ? publicConvoStore.convos
    : publicConvoStore.convos.filter((convo) => convo.view === activeTab.value),
)

// 누른 대화 (null 이면 상세가 닫힌 상태)
const pickedConvo = ref(null)

// 상세를 열 때 그 대화의 메시지를 받아온다 (목록 응답에는 메시지가 없다)
async function openConvo(convo) {
  pickedConvo.value = convo
  await publicConvoStore.loadMessages(convo)
}

// 관계를 바꾸면 목록이 달라지므로 열려 있던 상세는 닫는다
watch(activeTab, () => {
  pickedConvo.value = null
})
</script>

<template>
  <div class="page">
    <div class="container">
      <div class="body">
        <!-- 이름 + AI 한마디를 한 박스에 (스펙트럼 카드와 같은 모양, 그라데이션 없음) -->
        <!--
          과거 기록을 보고 있으면 카드 라벨에 날짜가 붙고(2026.04.20 기록 · …),
          오른쪽 버튼이 "지금 내 프로필 보기" 하나로 바뀐다.
          (예전에는 카드 위에 안내 줄을 따로 뒀는데 군더더기여서 없앴다)
        -->
        <ProfileIdentityCard
          :label="identityLabel"
          :back-to-now="snapshotId ? `/profile?relation=${activeTab}` : ''"
          :name="me.name"
          :nickname="me.nickname"
          :image-url="me.userImageUrl"
          :comment-title="shownData.comment.title || '아직 분석 결과가 없어요'"
          :comment-description="
            shownData.comment.description ||
            '대화를 업로드하고 분석이 끝나면 이곳에 나의 대화 성향이 나타나요.'
          "
        />

        <RelationTabs v-model="activeTab" :tabs="tabs" />

        <!-- 분석 전이거나 불러오지 못했을 때 -->
        <p v-if="loadError" class="notice error">{{ loadError }}</p>
        <p v-else-if="loading" class="notice">불러오는 중이에요…</p>
        <p v-else-if="!current.hasProfile" class="notice">
          이 관계의 분석 결과가 아직 없어요. 메인 화면에서 대화를 업로드하면 분석이 시작돼요.
        </p>

        <!-- 상세로 갈 때 지금 보고 있는 관계를 실어 보낸다 (상세에는 관계 선택이 없다) -->
        <SpectrumCard
          :metrics="metrics"
          :types="types"
          :summary="spectrumSummary"
          :to="detailLink('/spectrum', activeTab)"
        />

        <div class="two-col">
          <!--
            관계를 고르면 왼쪽에서 폭이 자라며 나타나고,
            종합으로 돌아가면 폭이 0 으로 줄며 사라진다.
            안쪽 카드는 폭을 고정해 애니메이션 중 글자가 다시 줄바꿈되지 않게 했다.
          -->
          <div class="relation-slot" :class="{ open: !isAll }" :aria-hidden="isAll">
            <FriendCompareCard
              :title="`${slotRelation.name}인 나`"
              :groups="compareGroups"
              :summary="slotRelation.summary"
              foot="종합 프로필과 차이 보기"
              :to="detailLink('/friend-me', lastRelation)"
            />
          </div>

          <WordHabitCard
            :words="habitWords"
            :cloud-width="null"
            :cloud-height="isAll ? 220 : 170"
            :summary="wordHabitSummary"
            :to="detailLink('/word-habit', activeTab)"
          />
        </div>

        <!--
          맨 아래: 내가 공개를 허락한 대화.
          9번 공유 설정 화면과 같은 부품·같은 데이터라 두 화면이 어긋나지 않는다.

          ⚠️ 과거 기록을 볼 때는 감춘다. 공개 목록은 "지금" 공개 중인 대화라서
             과거 프로필 아래에 두면 그때 공개했던 것처럼 보인다.
        -->
        <PublicConvoList
          v-if="!snapshotId"
          :name="me.name"
          :convos="visibleConvos"
          :view-label="isAll ? '' : current.name"
          :loading="publicConvoStore.loading"
          :error="publicConvoStore.error"
          @open="openConvo"
        />
      </div>
    </div>

    <!-- 대화를 누르면 페이지를 옮기지 않고 가운데 모달로 뜬다 -->
    <PublicConvoDetail
      :convo="pickedConvo"
      :name="me.name"
      :relation="isAll ? '종합' : current.name"
      ai-label="내 AI"
      @close="pickedConvo = null"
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

/* 시안 Inner 1400 ÷ 1.3672 = 1024 */
.container {
  width: min(1024px, 100% - 48px);
}

.body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 24px;
}

.two-col {
  display: flex;
  align-items: stretch;
  gap: 0;
}

/* 관계 카드 자리 — 폭이 0 ↔ 482px 로 애니메이션된다 */
.relation-slot {
  flex: 0 0 0;
  min-width: 0;
  display: flex;
  opacity: 0;
  overflow: hidden;
  transition:
    flex-basis 0.45s cubic-bezier(0.4, 0, 0.2, 1),
    margin-right 0.45s cubic-bezier(0.4, 0, 0.2, 1),
    opacity 0.3s ease;
}
.relation-slot.open {
  /* 976 = 482 + 12 + 482 */
  flex-basis: 482px;
  margin-right: 12px;
  opacity: 1;
}
/* 폭을 고정해 두면 슬롯이 좁아질 때 글자가 다시 배치되지 않고 잘려서 자연스럽다 */
.relation-slot > * {
  flex: 0 0 482px;
  width: 482px;
}

@media (prefers-reduced-motion: reduce) {
  .relation-slot {
    transition: none;
  }
}

@media (max-width: 1000px) {
  /* 좁은 화면에서는 위아래로 쌓는다 (폭 애니메이션 대신 그냥 보이기) */
  .two-col {
    flex-direction: column;
    gap: 12px;
  }
  .relation-slot {
    flex: 0 0 auto;
    opacity: 1;
    transition: none;
  }
  .relation-slot:not(.open) {
    display: none;
  }
  .relation-slot.open {
    margin-right: 0;
  }
  .relation-slot > * {
    flex: 1;
    width: auto;
  }
}

@media (max-width: 640px) {
  .body {
    padding-inline: 0;
  }
}

/* 분석 전 · 로딩 · 오류 안내 */
.notice {
  margin: 0;
  padding: 14px 16px;
  border-radius: 12px;
  background: rgba(0, 0, 0, 0.04);
  font-size: 14px;
  line-height: 1.5;
  color: #555;
}

.notice.error {
  background: rgba(209, 67, 67, 0.08);
  color: #d14343;
}
</style>
