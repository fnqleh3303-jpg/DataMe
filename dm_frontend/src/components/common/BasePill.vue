<!--
  BasePill = 알약 모양 선택 버튼
  업로드 방식 탭과 관계 선택 칩이 같은 스타일이라 하나로 쓴다.

  크기는 회원가입/로그인 화면과 같은 스케일(md)에 맞춰져 있다.

  사용 예:
    <BasePill :active="source === 'kakao'" @click="source = 'kakao'">카카오톡</BasePill>
-->
<script setup>
defineProps({
  // 선택된 상태면 브랜드 그라데이션으로 채워진다
  active: {
    type: Boolean,
    default: false,
  },
})
</script>

<template>
  <button type="button" class="pill" :class="{ active }">
    <slot />
  </button>
</template>

<style scoped>
.pill {
  padding: 9.6px 19.2px;
  border: none;
  /* Figma 는 테두리를 프레임 안쪽에 그린다 → border 대신 inset 그림자 */
  box-shadow: inset 0 0 0 1.2px var(--dm-border-violet-40);
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-white-55);
  font-size: 15.6px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s;
}
.pill:hover:not(.active) {
  color: var(--dm-brand-purple);
}

.pill.active {
  box-shadow: none;
  background: var(--dm-gradient-brand);
  color: #fff;
}
</style>
