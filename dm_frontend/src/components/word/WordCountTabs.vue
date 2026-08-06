<!--
  WordCountTabs = 구름에 보여줄 단어 수 고르기 (30 / 20 / 10)

  프로필의 "자주 쓰는 단어" 카드와 말습관 상세 화면이 함께 쓴다.
  말습관 상세의 보기 전환 버튼(.tabs)과 같은 모양이라 나란히 놓아도 어긋나지 않는다.
-->
<script setup>
import { WORD_LIMITS } from '@/utils/wordCloud'

defineProps({
  modelValue: { type: Number, default: WORD_LIMITS[0] },
  options: { type: Array, default: () => WORD_LIMITS },
})

const emit = defineEmits(['update:modelValue'])
</script>

<template>
  <div class="counts" role="group" aria-label="보여줄 단어 수">
    <button
      v-for="option in options"
      :key="option"
      type="button"
      class="count"
      :class="{ active: modelValue === option }"
      :aria-pressed="modelValue === option"
      :title="`단어 ${option}개 보기`"
      @click="emit('update:modelValue', option)"
    >
      {{ option }}
    </button>
  </div>
</template>

<style scoped>
.counts {
  display: flex;
  flex-shrink: 0;
  gap: 2px;
  padding: 3px;
  border-radius: 10px;
  background: var(--dm-surface-violet-12);
}
.count {
  padding: 5px 9px;
  border: none;
  border-radius: 7px;
  background: transparent;
  font-family: inherit;
  font-size: 11.5px;
  font-weight: 600;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s,
    box-shadow 0.2s;
}
.count:hover:not(.active) {
  background: var(--dm-surface-violet-15);
  color: var(--dm-text-heading);
}
.count.active {
  background: var(--dm-surface-violet-18);
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08);
  color: var(--dm-brand-purple);
}
</style>
