<!--
  ProfileAvatar = 프로필 사진 자리 부품
  아직 실제 프로필 이미지 업로드 기능이 없어서, 랜딩 페이지의 "민" 아바타와
  같은 그라데이션 + 이니셜로 표시한다. (나중에 src 를 주면 이미지로 대체)

  ring: 랜딩 카드처럼 무지개(conic) 테두리를 두른다 — 프로필 사진 느낌용
-->
<script setup>
import { computed } from 'vue'

const props = defineProps({
  // 지름(px)
  size: { type: Number, default: 40 },
  initial: { type: String, default: '민' },
  // 실제 프로필 이미지 URL (생기면 이니셜 대신 표시)
  src: { type: String, default: '' },
  ring: { type: Boolean, default: false },
})

// 링 두께는 크기에 비례 (44px 아바타 기준 3px)
const ringWidth = computed(() => Math.max(2, Math.round(props.size * 0.07)))
</script>

<template>
  <div class="wrap" :class="{ ring }" :style="ring ? { padding: ringWidth + 'px' } : undefined">
    <img
      v-if="src"
      :src="src"
      alt=""
      class="face"
      :style="{ width: size + 'px', height: size + 'px' }"
    />
    <div
      v-else
      class="face initial"
      :style="{ width: size + 'px', height: size + 'px', fontSize: size * 0.38 + 'px' }"
    >
      {{ initial }}
    </div>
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
}
.face.initial {
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--dm-gradient-avatar);
  color: #fff;
  font-weight: 800;
  line-height: 1;
}
</style>
