<!--
  PublicProfileView = 공유 링크를 받은 사람이 보는 공개 프로필 ('/u/:userId')

  공유 설정(9번 화면)에서 만든 링크(shareUrl = '/u/123')가 열리는 곳이다.
  로그인 없이 볼 수 있어야 하므로 라우터에서 meta.public 으로 열어 뒀다.

  화면은 8-2(친구 공개 프로필)와 같은 부품(FriendProfileCard)을 쓴다.
  같은 부품이라 "공유 설정의 미리보기"와 실제로 보이는 모습이 어긋나지 않는다.

  서버는 공개된 관계만 내려준다 (GET /users/{userId}/public-profile).
    · visibleRelations 가 비어 있으면 → 아직 아무것도 공개하지 않은 사람
    · 관계 버튼을 누르면 그 관계로 다시 받아온다
-->
<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import FriendProfileCard from '@/components/friend/FriendProfileCard.vue'
import { getPublicProfile } from '@/api/profileShare'
import { toCloudWords } from '@/utils/wordCloud'

// 서버의 관계 코드 → 화면에 쓰는 이름 (다른 화면과 같은 표기)
const RELATION_LABEL = {
  overall: '종합',
  friend: '친구',
  romantic: '연인',
  family: '가족',
  colleague: '동료',
  other: '기타',
}

const route = useRoute()
const userId = computed(() => route.params.userId)

const loading = ref(true)
const loadError = ref('')
const owner = ref({ name: '', nickname: '', profileImageUrl: '' })
const relations = ref([])
const selectedId = ref(null)
const profile = ref(null)

/*
  관계 버튼 목록. FriendProfileCard 는 key/label 을 쓰므로 맞춰 준다.
  relationId 를 key 로 쓰면 버튼을 누를 때 그대로 서버에 넘길 수 있다.
*/
const views = computed(() =>
  relations.value.map((item) => ({
    key: String(item.relationId),
    label: RELATION_LABEL[item.relationType] ?? item.relationType,
  })),
)

const activeView = computed(() => (selectedId.value ? String(selectedId.value) : ''))

// 아직 못 받아왔을 때도 템플릿이 안전하게 읽도록 빈 값을 채워 둔다
const view = computed(() => ({
  headline: profile.value?.conversationType ?? '',
  traitNote: profile.value?.conversationTypeIntro ?? '',
  axes: (profile.value?.spectrum ?? []).map((metric) => ({
    label: metric.label,
    score: metric.score,
    type: metric.dominantTag?.label ?? '',
  })),
  words: toCloudWords(
    (profile.value?.wordCounts ?? []).map((item) => ({ word: item.word, count: item.count })),
  ),
}))

// 공개된 관계가 하나도 없으면 프로필 자체를 보여줄 수 없다
const nothingShared = computed(() => !loading.value && !loadError.value && !profile.value)

async function load(relationId = null) {
  loading.value = true
  loadError.value = ''
  try {
    const data = await getPublicProfile(userId.value, relationId)
    owner.value = data?.owner ?? owner.value
    relations.value = data?.visibleRelations ?? []
    selectedId.value = data?.selectedRelation?.relationId ?? null
    profile.value = data?.profile ?? null
  } catch (error) {
    // 404(없는 사용자) · 403(공개 안 함) 모두 서버 메시지를 그대로 보여준다
    loadError.value = error?.message ?? '공개 프로필을 불러오지 못했어요.'
    profile.value = null
  } finally {
    loading.value = false
  }
}

function pickRelation(key) {
  const id = Number(key)
  if (!id || id === selectedId.value) return
  load(id)
}

onMounted(() => load())
// 주소의 userId 가 바뀌면 (다른 사람 링크로 이동) 처음부터 다시 받는다
watch(userId, () => load())
</script>

<template>
  <div class="page">
    <div class="column">
      <header class="titles">
        <p class="eyebrow">공개 프로필</p>
        <h1 class="title">
          {{ owner.name ? `${owner.name}님의 프로필` : '공개 프로필' }}
        </h1>
        <p class="lead">대화 데이터로 만든 프로필 중 공개된 관계만 볼 수 있어요.</p>
      </header>

      <p v-if="loading" class="notice">불러오는 중이에요…</p>
      <p v-else-if="loadError" class="notice error">{{ loadError }}</p>
      <p v-else-if="nothingShared" class="notice">
        아직 공개된 프로필이 없어요. 주인이 공개 설정을 바꾸면 볼 수 있어요.
      </p>

      <!-- 8-2 친구 공개 프로필과 같은 박스 -->
      <FriendProfileCard
        v-else
        :name="owner.name"
        :nickname="owner.nickname"
        :image-url="owner.profileImageUrl || ''"
        :view="view"
        :views="views"
        :active-view="activeView"
        @update:active-view="pickRelation"
      />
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

/* 8-2 왼쪽 박스와 같은 폭 (혼자 놓이므로 가운데 정렬) */
.column {
  width: min(560px, 100% - 48px);
  padding: 40px 0 48px;
}

.titles {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 20px;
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

.notice {
  padding: 24px 0;
  font-size: 14px;
  line-height: 21px;
  color: var(--dm-text-muted);
}
.notice.error {
  color: var(--dm-red-62);
}
</style>
