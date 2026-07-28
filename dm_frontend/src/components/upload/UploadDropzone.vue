<!--
  UploadDropzone = 파일을 끌어다 놓거나 직접 골라서 올리는 영역

  파일을 보관하지는 않고, 고른 파일 목록만 부모에게 알려준다(select 이벤트).
  실제로 어디에 담고 서버로 보낼지는 부모(ChatUploadView)가 결정한다.
-->
<script setup>
import { ref } from 'vue'
import BaseButton from '@/components/common/BaseButton.vue'
import iconFilePlus from '@/assets/icons/file-plus.svg'

const props = defineProps({
  // 고를 수 있는 확장자 (input 의 accept 속성)
  accept: {
    type: String,
    default: '.txt',
  },
})

const emit = defineEmits(['select'])

const fileInput = ref(null)
const isDragging = ref(false)

function openFilePicker() {
  fileInput.value?.click()
}

// input 으로 고른 경우
function onInputChange(event) {
  emit('select', Array.from(event.target.files ?? []))
  // 같은 파일을 다시 골라도 change 가 발생하도록 값을 비운다
  event.target.value = ''
}

// 끌어다 놓은 경우
function onDrop(event) {
  isDragging.value = false
  emit('select', Array.from(event.dataTransfer?.files ?? []))
}
</script>

<template>
  <div
    class="dropzone"
    :class="{ dragging: isDragging }"
    @dragenter.prevent="isDragging = true"
    @dragover.prevent="isDragging = true"
    @dragleave.prevent="isDragging = false"
    @drop.prevent="onDrop"
  >
    <img :src="iconFilePlus" alt="" class="icon" />

    <div class="text">
      <p class="guide">파일을 여기에 끌어다 놓으세요</p>
      <p class="or">또는</p>
    </div>

    <BaseButton class="pick-btn" variant="gradient" @click="openFilePicker">파일 선택</BaseButton>

    <!-- 실제 파일 input 은 숨기고, 버튼을 누르면 대신 클릭시킨다 -->
    <input
      ref="fileInput"
      type="file"
      class="hidden-input"
      multiple
      :accept="props.accept"
      @change="onInputChange"
    />
  </div>
</template>

<style scoped>
.dropzone {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14.4px;
  padding: 36px;
  border: 1.5px dashed var(--dm-border-violet-60);
  border-radius: var(--dm-radius-lg);
  background: var(--dm-surface-white-50);
  transition:
    background 0.2s,
    border-color 0.2s;
}
/* 파일을 끌고 들어온 동안 강조 */
.dropzone.dragging {
  border-color: var(--dm-brand-purple);
  background: var(--dm-surface-violet-12);
}

.icon {
  display: block;
  width: 28px;
  height: 28px;
}

.text {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4.8px;
  text-align: center;
}

.guide {
  font-size: 16.8px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.or {
  font-size: 14.4px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/*
  BaseButton(md) 은 `padding: 16.8px 0` 로 가로 100% 전용이다.
  인라인 버튼으로 쓰려면 좌우 여백을 더해야 하는데, `.btn.md` 보다
  특이도가 높아야 이겨서 element+class 두 개로 선택한다.
*/
.dropzone button.pick-btn {
  padding: 0 24px;
}

.hidden-input {
  display: none;
}
</style>
