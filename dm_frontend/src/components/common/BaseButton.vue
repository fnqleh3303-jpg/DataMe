<!--
  BaseButton = "재사용 부품(레고 블록)" 예시
  여러 페이지에서 똑같이 쓰는 버튼을 한 번 만들어두고 가져다 쓴다.

  사용 예:
    <BaseButton @click="onSave">저장</BaseButton>
    <BaseButton variant="ghost">취소</BaseButton>
-->
<script setup>
// props = 부모가 이 부품에 넘겨주는 설정값
defineProps({
  variant: {
    type: String,
    default: 'primary', // 'primary' | 'ghost'
  },
})
</script>

<template>
  <button class="btn" :class="variant">
    <!-- 버튼 안에 들어갈 글자/아이콘은 부모가 채워준다 -->
    <slot />
  </button>
</template>

<style scoped>
.btn {
  padding: 0.5rem 1rem;
  border-radius: 6px;
  border: 1px solid transparent;
  cursor: pointer;
  font-size: 0.95rem;
}
.btn.primary {
  background: hsla(160, 100%, 37%, 1);
  color: white;
}
.btn.ghost {
  background: transparent;
  border-color: var(--color-border);
  color: var(--color-text);
}
</style>
