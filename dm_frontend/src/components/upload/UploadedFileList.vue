<!--
  UploadedFileList = 올린 파일들을 한 줄씩 보여주는 목록
  휴지통 버튼을 누르면 "이 파일을 지워달라"고 부모에게 알린다(remove 이벤트).
-->
<script setup>
import iconTrash from '@/assets/icons/trash.svg'

defineProps({
  // [{ id, name, size }] 형태의 배열
  files: {
    type: Array,
    required: true,
  },
})

defineEmits(['remove'])

// 바이트 → MB 로 보기 좋게 변환
function formatSize(bytes) {
  return `${(bytes / 1024 / 1024).toFixed(2)}MB`
}
</script>

<template>
  <ul v-if="files.length" class="list">
    <li v-for="file in files" :key="file.id" class="item">
      <span class="name">{{ file.name }} ({{ formatSize(file.size) }})</span>

      <button type="button" class="remove" aria-label="파일 삭제" @click="$emit('remove', file.id)">
        <img :src="iconTrash" alt="" width="24" height="24" />
      </button>
    </li>
  </ul>
</template>

<style scoped>
.list {
  display: flex;
  flex-direction: column;
  gap: 9.6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14.4px 19.2px;
  /* 테두리를 안쪽에 그려 카드 높이가 늘어나지 않게 한다 */
  box-shadow: inset 0 0 0 1.2px var(--dm-border-violet-35);
  border-radius: var(--dm-radius-lg);
  background: var(--dm-surface-white-50);
}

.name {
  font-size: 15.6px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.remove {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  margin: -2px -4px;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  transition: opacity 0.2s;
}
.remove:hover {
  opacity: 0.6;
}
.remove img {
  display: block;
}
</style>
