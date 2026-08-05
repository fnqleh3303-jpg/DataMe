<!--
  HistoryCompareView = 이전 기록 목록 ('/history')
  Figma: 5-1-b. 이전 기록 비교 (Relationship Prism) = 533:3442

  ⚠️ 이 화면만 시안 값을 읽지 못하고 만들었다.
     작업 시점에 Figma MCP 가 호출 한도(Starter plan)에 걸려 노드를 열 수 없었다.
     그래서 폭·간격·색은 같은 계열 화면의 규칙을 그대로 따랐다.

  들어오는 길: 내 프로필(5-1) 헤더의 "이전 기록 비교하기" 버튼
  나가는 길:  줄을 누르면 그 기록의 프로필(5-1)로 간다

  ⚠️ 예전에는 요약 · 지표별 변화 · 역할 변화 박스가 함께 있었는데 모두 걷어냈다.
     지금은 기록 목록 하나만 두고, 줄마다 날짜와 "얼마나 지났는지"만 보여준다.

  목록은 GET /profiles/me/history 로 받는다.
  줄을 누르면 그 기록이 갱신한 관계로 프로필을 연다.
-->
<script setup>
import { computed, onMounted, ref } from 'vue'
import { fetchProfileHistory } from '@/api/profile'

// 기록의 관계를 프로필 화면이 쓰는 key 로 옮긴다 (?relation=friend)
const KEY_BY_TYPE = {
  overall: 'all',
  friend: 'friend',
  romantic: 'lover',
  family: 'family',
  colleague: 'coworker',
  other: 'etc',
}

const items = ref([])
const loading = ref(true)
const loadError = ref('')

onMounted(async () => {
  try {
    const slice = await fetchProfileHistory({ size: 20 })
    items.value = slice?.items ?? []
  } catch (error) {
    loadError.value = error?.message ?? '이전 기록을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
})

// 2026-07-20T13:30:00 → 2026.07.20
function formatDate(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}.${month}.${day}`
}

/*
  지금으로부터 얼마나 지났는지.
  달 수로 세고 12달이 넘으면 해로 바꾼다.
  그 달의 날짜가 아직 안 지났으면(4월 20일 기록을 5월 3일에 보면) 한 달을 빼서
  실제보다 오래된 것처럼 보이지 않게 한다.
*/
function timeAgo(then) {
  const now = new Date()
  let months = (now.getFullYear() - then.getFullYear()) * 12 + (now.getMonth() - then.getMonth())
  if (now.getDate() < then.getDate()) months -= 1

  if (months < 1) return '이번 달'
  if (months < 12) return `${months}개월 전`
  return `${Math.floor(months / 12)}년 전`
}

const rows = computed(() =>
  items.value
    .map((item) => {
      const at = new Date(item.snapshotAt)
      if (Number.isNaN(at.getTime())) return null
      return {
        id: item.snapshotProfileId,
        date: formatDate(at),
        ago: timeAgo(at),
        // 그 기록이 갱신한 관계로 프로필을 열어준다
        relationKey: KEY_BY_TYPE[item.relationType] ?? 'all',
      }
    })
    .filter(Boolean),
)
</script>

<template>
  <div class="page">
    <div class="column">
      <header class="titles">
        <h1 class="title">이전 기록</h1>
        <p class="subtitle">기록을 누르면 그때의 프로필을 볼 수 있어요</p>
      </header>

      <section class="panel">
        <h2 class="section-title">기록 목록</h2>

        <p v-if="loadError" class="notice">{{ loadError }}</p>
        <p v-else-if="loading" class="notice">불러오는 중이에요…</p>
        <p v-else-if="!rows.length" class="notice">
          아직 기록이 없어요. 대화를 분석하면 그때마다 기록이 쌓여요.
        </p>

        <!--
          각 줄 전체가 링크 → 5-1 프로필.
          snapshot 을 함께 넘겨야 "그때의 프로필"이 열린다.
          (relation 만 넘기면 지금 프로필이 그 관계로 열려 버린다)
        -->
        <ul v-else class="records">
          <li v-for="(row, index) in rows" :key="row.id">
            <RouterLink
              :to="`/profile?relation=${row.relationKey}&snapshot=${row.id}`"
              class="card record"
              :class="{ now: index === 0 }"
              :aria-label="`${row.date} 기록 프로필 보기`"
            >
              <span class="record-date">{{ row.date }}</span>
              <span class="record-ago">{{ row.ago }}</span>
              <svg
                class="record-arrow"
                width="18.4"
                height="18.4"
                viewBox="0 0 18.4 18.4"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M6.9 4.6 L11.5 9.2 L6.9 13.8"
                  stroke="currentColor"
                  stroke-width="1.53333"
                />
              </svg>
            </RouterLink>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>

<style scoped>
/* 로딩 · 오류 · 기록 없음 안내 */
.notice {
  margin: 12px 0 0;
  padding: 14px 16px;
  border-radius: 12px;
  background: rgba(0, 0, 0, 0.04);
  font-size: 14px;
  line-height: 1.5;
  color: #555;
  text-align: center;
}

.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

/* 내 프로필(5-1) 과 같은 격자 */
.column {
  width: min(1024px, 100% - 48px);
  padding: 24px 0 40px;
}

.titles {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.title {
  font-size: 25px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.subtitle {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.panel {
  margin-top: 16px;
  padding: 16px 20px 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
}

.section-title {
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.records {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
}

/* 마우스를 올리면 살짝 커지며 떠오른다 (transform 이라 옆 줄 배치는 그대로) */
.card {
  display: flex;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 12px;
  background: var(--dm-surface-white-65);
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.card:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}

.card.record {
  flex-direction: row;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  white-space: nowrap;
  /* 박스 안이라 줄도 연한 보라 (겉 박스와 구분) */
  background: var(--dm-surface-violet-8);
}
.card.record:hover {
  background: var(--dm-surface-violet-14);
}
/* 가장 최근 기록만 배경을 살짝 진하게 */
.card.record.now {
  background: var(--dm-surface-violet-16);
}
.card.record.now:hover {
  background: var(--dm-surface-violet-18);
}

.record-date {
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.record-ago {
  flex: 1;
  min-width: 0;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 줄에 마우스를 올리면 화살표가 진해지며 살짝 오른쪽으로 밀린다 */
.record-arrow {
  flex-shrink: 0;
  color: var(--dm-text-muted);
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    color 0.28s ease;
}
.card.record:hover .record-arrow {
  transform: translateX(3px);
  color: var(--dm-brand-purple);
}

/* 움직임을 줄이는 설정이면 크기 변화 없이 색만 바뀐다 */
@media (prefers-reduced-motion: reduce) {
  .card,
  .record-arrow {
    transition: none;
  }
  .card:hover,
  .card.record:hover .record-arrow {
    transform: none;
  }
}

@media (max-width: 520px) {
  .column {
    width: 100%;
    padding-inline: 16px;
  }
}
</style>
