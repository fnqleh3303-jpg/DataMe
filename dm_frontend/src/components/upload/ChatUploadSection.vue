<!--
  ChatUploadSection = 채팅 데이터 업로드 본문
  Figma: DataMe — Full App / node 219-614

  ⚠️ 폭·글자 크기는 Figma(1400px 풀블리드 + 13~16px)를 그대로 쓰지 않고,
     로그인/회원가입 화면과 같은 스케일(600px 컬럼 + md 사이즈)로 맞췄다.
     시안 그대로 두면 데스크톱에서 모바일 화면을 늘린 것처럼 보이기 때문.

  쓰이는 곳은 메인 화면(/) 의 "대화 분석" 구역 한 곳뿐이다.
  채팅 업로드는 여기서만 한다. (예전에 있던 /upload 전용 페이지는 없앴다)
  본문을 부품으로 빼 둔 이유는 MainView 가 너무 길어지지 않게 하려는 것이다.

  분석 시작 버튼을 누르면 start 이벤트만 올린다.
  (로그인 검사·이동은 쓰는 쪽이 정한다 — 메인 화면은 로그인 화면으로 보낼 수도 있다)

  아직 분석 로직은 없고, 화면 동작(탭 선택 / 파일 목록 추가·삭제)까지만 구현되어 있다.
-->
<script setup>
import { onMounted, ref, watch } from 'vue'
import { fetchRelations } from '@/api/analysis'
import { summarizeChat, toScope } from '@/utils/chatPreview'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePill from '@/components/common/BasePill.vue'
import UploadDropzone from '@/components/upload/UploadDropzone.vue'
import UploadedFileList from '@/components/upload/UploadedFileList.vue'
import AnalysisScopeCard from '@/components/upload/AnalysisScopeCard.vue'

const props = defineProps({
  // 버튼 아래에 덧붙일 안내 (예: 로그인해야 시작할 수 있다는 알림)
  note: { type: String, default: '' },
  // 파일이 없어도 버튼을 누를 수 있게 할지 (로그인 안내를 먼저 보여주고 싶을 때)
  alwaysEnabled: { type: Boolean, default: false },
  /*
    미리 골라둘 관계 (예: 'romantic').
    홈의 "연인 대화 올리기" 처럼 어떤 관계를 채우러 오는 경우에 쓴다.
    목록을 받아온 뒤 이 값에 해당하는 관계가 선택된 상태로 시작한다.
  */
  presetRelationType: { type: String, default: '' },
})

const emit = defineEmits(['start'])

// ── 1. 어디서 가져온 대화인지 (카카오톡 / 인스타그램 DM / 기타)
//    guide 는 탭에 따라 바뀌는 안내 문구
const sources = [
  {
    key: 'kakao',
    label: '카카오톡',
    guide: [
      '카카오톡 대화 내보내기 후 .txt 파일을 업로드하세요',
      '설정 → 대화 내역 → 대화 내보내기',
    ],
  },
  {
    key: 'instagram',
    label: '인스타그램 DM',
    guide: [
      '인스타그램에서 내 정보를 다운로드한 뒤 업로드하세요',
      '설정 → 내 활동 → 정보 다운로드',
    ],
  },
  {
    key: 'etc',
    label: '기타 sns',
    guide: ['대화 내용이 담긴 텍스트 파일을 업로드하세요', '한 줄에 한 메시지 형태를 권장합니다'],
  },
]
const selectedSource = ref(sources[0])

// ── 2. 상대와의 관계
//    분석 요청에는 서버가 정한 relationId 를 그대로 실어 보내야 한다.
//    그래서 목록을 화면에 박아두지 않고 GET /relation 으로 받아온다.
//    (relationType 은 friend / romantic 같은 영문 코드라 라벨만 우리말로 바꾼다)
/*
  ⚠️ '전체'(overall)는 고를 수 없다.
     종합 프로필은 관계별 분석 결과를 합쳐 서버가 만드는 값이라,
     사용자가 "전체"로 대화를 올릴 일이 없다. 목록에서 빼둔다.
*/
const RELATION_LABELS = {
  friend: '친구',
  romantic: '연인',
  family: '가족',
  colleague: '동료',
  other: '기타',
}

const relations = ref([])
const selectedRelation = ref(null)
const relationError = ref('')

onMounted(async () => {
  try {
    const list = await fetchRelations()
    relations.value = list
      // 라벨이 있는 관계만 남긴다 (= overall 제외)
      .filter((item) => RELATION_LABELS[item.relationType])
      .map((item) => ({
        relationId: item.relationId,
        relationType: item.relationType,
        label: RELATION_LABELS[item.relationType],
      }))

    // 미리 고르라고 넘어온 관계가 있으면 그것부터 (없으면 첫 번째)
    const preset = props.presetRelationType
      ? relations.value.find((item) => item.relationType === props.presetRelationType)
      : null
    selectedRelation.value = preset ?? relations.value[0] ?? null
  } catch {
    // 로그인 전이면 401 이 난다. 임의의 id 를 지어내면 엉뚱한 관계로 저장되므로
    // 목록을 비워두고 안내만 띄운다.
    relationError.value = '관계 목록을 불러오지 못했어요. 로그인 후 다시 시도해 주세요.'
  }
})

/*
  쓰는 쪽에서 관계를 바꿔 넘기면 (예: 홈에서 "가족 대화 올리기" 를 눌렀다가
  다시 "연인 대화 올리기" 를 누르는 경우) 그 관계로 다시 골라준다.
*/
watch(
  () => props.presetRelationType,
  (type) => {
    if (!type) return
    const found = relations.value.find((item) => item.relationType === type)
    if (found) selectedRelation.value = found
  },
)

// ── 3. 올린 파일 목록
//    File 객체를 그대로 두면 화면에서 다루기 번거로워, 필요한 값만 뽑아 담는다.
const files = ref([])
let nextId = 1

function addFiles(selected) {
  for (const file of selected) {
    files.value.push({
      id: nextId++,
      name: file.name,
      size: file.size,
      raw: file, // 나중에 서버로 보낼 때 쓸 원본
    })
  }
  refreshScope()
}

function removeFile(id) {
  files.value = files.value.filter((file) => file.id !== id)
  refreshScope()
}

/*
  ── 4. 분석 범위 ─────────────────────────────
  올린 파일을 브라우저에서 바로 훑어 참여자·기간·메시지 수를 센다.
  서버에 묻지 않으므로 업로드 전에도 즉시 보여줄 수 있고,
  대화 원문이 밖으로 나가지 않는다.
*/
const analysisScope = ref(toScope(null))
const scopeWarning = ref('')
// 파일을 여러 번 바꿔도 마지막 결과만 반영되도록 (늦게 끝난 옛 계산 무시)
let scopeSeq = 0

async function refreshScope() {
  const seq = ++scopeSeq
  const picked = files.value.map((file) => file.raw)

  if (!picked.length) {
    analysisScope.value = toScope(null)
    scopeWarning.value = ''
    return
  }

  try {
    const texts = await Promise.all(picked.map((file) => file.text()))
    if (seq !== scopeSeq) return

    const summary = summarizeChat(texts.join('\n'))
    analysisScope.value = toScope(summary)
    /*
      형식을 못 읽으면 서버 분석도 같은 이유로 실패한다.
      올리기 전에 미리 알려주는 편이 낫다.
    */
    scopeWarning.value =
      summary.messageCount === 0
        ? '대화를 읽지 못했어요. 카카오톡에서 내보낸 .txt 파일이 맞는지 확인해 주세요.'
        : ''
  } catch {
    if (seq !== scopeSeq) return
    analysisScope.value = toScope(null)
    scopeWarning.value = '파일을 읽지 못했어요.'
  }
}

function start() {
  emit('start', {
    source: selectedSource.value.key,
    // 서버로 보낼 값과 화면에 보여줄 값을 같이 넘긴다
    relationId: selectedRelation.value?.relationId ?? null,
    // 분석이 끝난 뒤 그 관계 프로필로 보내려면 서버 코드(friend/romantic…)가 필요하다
    relationType: selectedRelation.value?.relationType ?? '',
    relation: selectedRelation.value?.label ?? '',
    // File 원본만 뽑아 넘긴다 (암호화할 때 .text() 로 읽는다)
    files: files.value.map((file) => file.raw),
  })
}
</script>

<template>
  <div class="column">
    <!-- 출처 선택 -->
    <div class="tabs">
      <BasePill
        v-for="source in sources"
        :key="source.key"
        :active="selectedSource.key === source.key"
        @click="selectedSource = source"
      >
        {{ source.label }}
      </BasePill>
    </div>

    <!-- 선택한 출처에 맞는 안내 문구 -->
    <p class="guide-1">{{ selectedSource.guide[0] }}</p>
    <p class="guide-2">{{ selectedSource.guide[1] }}</p>

    <!-- 관계 선택 (목록은 서버에서 받아온다) -->
    <div class="relations">
      <BasePill
        v-for="relation in relations"
        :key="relation.relationId"
        :active="selectedRelation?.relationId === relation.relationId"
        @click="selectedRelation = relation"
      >
        {{ relation.label }}
      </BasePill>
    </div>
    <p v-if="relationError" class="relation-error">{{ relationError }}</p>

    <!-- 올린 파일 목록 (파일이 없으면 렌더되지 않는다) -->
    <div v-if="files.length" class="files">
      <UploadedFileList :files="files" @remove="removeFile" />
    </div>

    <div class="dropzone">
      <UploadDropzone accept=".txt" @select="addFiles" />
    </div>

    <!-- 분석 범위 확인 (올린 파일에서 바로 계산한다) -->
    <div class="scope">
      <AnalysisScopeCard :scope="analysisScope" />
      <p v-if="scopeWarning" class="scope-warning">{{ scopeWarning }}</p>
    </div>

    <BaseButton
      class="start-btn"
      variant="gradient"
      size="lg"
      block
      :disabled="!alwaysEnabled && !files.length"
      @click="start"
    >
      분석 시작하기
    </BaseButton>

    <p v-if="note" class="note">{{ note }}</p>
  </div>
</template>

<style scoped>
/* 로그인 화면(206:604)과 동일한 폭 */
.column {
  display: flex;
  flex-direction: column;
  width: 600px;
  max-width: 100%;
}

.tabs,
.relations {
  display: flex;
  flex-wrap: wrap;
  gap: 9.6px;
}
.relations {
  margin-top: 16px;
}

.relation-error {
  margin-top: 8px;
  font-size: 13px;
  color: #d14343;
}

/* 파일 형식을 못 읽었을 때 — 올리기 전에 알려준다 */
.scope-warning {
  margin-top: 12px;
  font-size: 13px;
  line-height: 1.5;
  color: #d14343;
}

.guide-1 {
  margin-top: 24px;
  font-size: 15.6px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.guide-2 {
  margin-top: 9.6px;
  font-size: 14.4px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.files {
  margin-top: 24px;
}
.dropzone {
  margin-top: 24px;
}
.scope {
  margin-top: 36px;
}
.start-btn {
  margin-top: 24px;
}
.note {
  margin-top: 12px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}
</style>
