<!--
  ChatUploadView = 채팅 데이터 업로드 페이지 ('/upload')
  Figma: DataMe — Full App / node 219-614

  ⚠️ 폭·글자 크기는 Figma(1400px 풀블리드 + 13~16px)를 그대로 쓰지 않고,
     로그인/회원가입 화면과 같은 스케일(600px 컬럼 + md 사이즈)로 맞췄다.
     시안 그대로 두면 데스크톱에서 모바일 화면을 늘린 것처럼 보이기 때문.

  아직 분석 로직은 없고, 화면 동작(탭 선택 / 파일 목록 추가·삭제)까지만 구현되어 있다.
-->
<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import BaseButton from '@/components/common/BaseButton.vue'
import BasePill from '@/components/common/BasePill.vue'
import UploadDropzone from '@/components/upload/UploadDropzone.vue'
import UploadedFileList from '@/components/upload/UploadedFileList.vue'
import AnalysisScopeCard from '@/components/upload/AnalysisScopeCard.vue'

// ── 1. 어디서 가져온 대화인지 (카카오톡 / 인스타그램 DM / 기타)
//    guide 는 탭에 따라 바뀌는 안내 문구
const sources = [
  {
    key: 'kakao',
    label: '카카오톡',
    guide: [
      '카카오톡 대화 내보내기 후 .txt 파일을 업로드하세요',
      '설정 → 개인정보 → 대화 내보내기',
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
const relations = ['친구', '연인', '가족', '동료', '기타']
const selectedRelation = ref(relations[0])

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
}

function removeFile(id) {
  files.value = files.value.filter((file) => file.id !== id)
}

// ── 4. 분석 범위 (임시 더미 값 — 실제 분석 기능이 붙으면 교체)
const analysisScope = {
  participants: '홍길동 외 2인',
  period: '2025.01.01 – 2026.07.20',
  messageCount: '12,480개',
  excluded: '없음',
}

const router = useRouter()

function startAnalysis() {
  // TODO: 실제 업로드 / 분석 요청 연결 (지금은 진행 중 화면으로만 이동)
  router.push('/analyzing')
}
</script>

<template>
  <div class="page">
    <div class="column">
      <h1 class="title">채팅 데이터 업로드</h1>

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

      <!-- 관계 선택 -->
      <div class="relations">
        <BasePill
          v-for="relation in relations"
          :key="relation"
          :active="selectedRelation === relation"
          @click="selectedRelation = relation"
        >
          {{ relation }}
        </BasePill>
      </div>

      <!-- 올린 파일 목록 (파일이 없으면 렌더되지 않는다) -->
      <div v-if="files.length" class="files">
        <UploadedFileList :files="files" @remove="removeFile" />
      </div>

      <div class="dropzone">
        <UploadDropzone accept=".txt" @select="addFiles" />
      </div>

      <!-- 분석 범위 확인 -->
      <div class="scope">
        <AnalysisScopeCard :scope="analysisScope" />
      </div>

      <BaseButton
        class="start-btn"
        variant="gradient"
        size="lg"
        block
        :disabled="!files.length"
        @click="startAnalysis"
      >
        분석 시작하기
      </BaseButton>
    </div>
  </div>
</template>

<style scoped>
/* 로그인 화면과 같은 구조: 가운데 정렬된 컬럼 하나 */
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding-bottom: 80px;
}

/* 로그인 화면(206:604)과 동일한 폭 */
.column {
  display: flex;
  flex-direction: column;
  width: 600px;
  max-width: 100%;
}

.title {
  margin-top: 48px;
  font-size: 26.4px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.tabs,
.relations {
  display: flex;
  flex-wrap: wrap;
  gap: 9.6px;
}
.tabs {
  margin-top: 24px;
}
.relations {
  margin-top: 16px;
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

@media (max-width: 640px) {
  .column {
    padding: 0 20px;
  }
}
</style>
