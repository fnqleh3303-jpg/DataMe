<!--
  BaseButton = 재사용 버튼 부품

  variant: 'gradient' (브랜드 그라데이션) | 'primary' | 'ghost'
  size   : 'md' (높이 48px) | 'sm' (인풋 안에 들어가는 작은 버튼)
  block  : true 면 가로 100%

  사용 예:
    <BaseButton variant="gradient" block>회원가입</BaseButton>
    <BaseButton variant="gradient" size="sm">인증하기</BaseButton>
-->
<script setup>
defineProps({
  variant: {
    type: String,
    default: 'gradient', // 'gradient' | 'primary' | 'ghost'
  },
  size: {
    type: String,
    default: 'md', // 'lg' | 'md' | 'sm'
  },
  block: {
    type: Boolean,
    default: false,
  },
})
</script>

<template>
  <button class="btn" :class="[variant, size, { block }]">
    <slot />
  </button>
</template>

<style scoped>
.btn {
  border: none;
  cursor: pointer;
  white-space: nowrap;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  /* Figma 텍스트 기준으로 전역 1.6 을 덮어씀 */
  line-height: var(--dm-lh-tight);
  transition: filter 0.2s;
}
.btn:hover {
  filter: brightness(1.05);
}
.btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

/* 크기 */
.btn.md {
  height: 48px;
  padding: 16.8px 0;
  border-radius: var(--dm-radius-lg);
  font-size: 18px;
  font-weight: 500;
}
/* Figma 206:630 LoginBtn = md 의 1.25배 */
.btn.lg {
  height: 60px;
  padding: 21px 0;
  border-radius: 18px;
  font-size: 22.5px;
  font-weight: 500;
}
.btn.sm {
  /* Figma 206:772 ExtraBtn = 77.8 x 30.4 (padding 7.2 / 14.4) */
  height: 30.4px;
  padding: 0 14.4px;
  border-radius: var(--dm-radius-sm);
  font-size: 13.2px;
  font-weight: 500;
}

/* 색상 */
.btn.gradient {
  background: var(--dm-gradient-brand);
  color: #fff;
}
.btn.primary {
  background: var(--dm-text-heading);
  color: #fff;
}
.btn.ghost {
  background: transparent;
  border: 1px solid var(--color-border);
  color: var(--color-text);
}

.btn.block {
  width: 100%;
}
</style>
