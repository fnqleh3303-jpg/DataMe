<!--
  ProfileAvatar = 프로필 사진 자리 부품

  src(실제 프로필 이미지 URL)가 있으면 그 사진을, 없으면
  프로필 화면과 같은 기본 이미지(avatar-default)를 보여준다.
  (예전에는 그라데이션 + 이니셜이었는데, 프로필 화면과 다르게 보여서 통일했다)

  ring: 랜딩 카드처럼 무지개(conic) 테두리를 두른다 — 프로필 사진 느낌용
-->
<script setup>
import { computed } from 'vue'
import avatarDefault from '@/assets/icons/avatar-default.svg'

const props = defineProps({
  // 지름(px)
  size: { type: Number, default: 40 },
  // 실제 프로필 이미지 URL (없으면 기본 이미지)
  src: { type: String, default: '' },
  ring: { type: Boolean, default: false },
})

// 링 두께는 크기에 비례 (44px 아바타 기준 3px)
const ringWidth = computed(() => Math.max(2, Math.round(props.size * 0.07)))
</script>

<template>
  <div class="wrap" :class="{ ring }" :style="ring ? { padding: ringWidth + 'px' } : undefined">
    <img
      :src="src || avatarDefault"
      alt=""
      class="face"
      :style="{ width: size + 'px', height: size + 'px' }"
    />
  </div>
</template>

<style scoped>
.wrap {
  display: inline-flex;
  border-radius: 50%;
  flex-shrink: 0;
}
.wrap.ring {
  background: conic-gradient(from 0deg, #b9a7f5, #9fe8d2, #ffd9a3, #ffb4a3, #b9a7f5);
}

.face {
  display: block;
  border-radius: 50%;
  object-fit: cover;
  /* 기본 이미지(svg)가 투명 배경이라 원이 비지 않게 옅은 바탕을 깐다 */
  background: var(--dm-surface-violet-8, rgba(184, 166, 232, 0.12));
}
</style>
