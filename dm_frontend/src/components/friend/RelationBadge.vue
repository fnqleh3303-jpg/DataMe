<!--
  RelationBadge = 이름 옆에 붙는 관계 배지 (친구 · 연인 …)

  시안(8-1 · 8-2)의 배지 색을 Prism 팔레트의 같은 자리로 옮겼다.
    친구  #eef7f0 바탕 / #39724a 글자  → 민트 계열
    연인  #fde9f0 바탕 / #9d3b63 글자  → 코랄 계열
  그 밖의 관계는 시안에 없어 보라 계열을 기본으로 둔다.

  "맞팔"(서로 팔로우) 은 팔로우 기능으로 바뀐 뒤 생긴 값이라 친구와 같은 민트를 쓴다.

  크기도 시안 그대로다. ("친구" 21px 2자 → 11px, 배지 37×17)
-->
<script setup>
import { computed } from 'vue'

const props = defineProps({
  relation: { type: String, required: true },
})

const tone = computed(() => {
  if (props.relation === '친구' || props.relation === '맞팔') return 'mint'
  if (props.relation === '연인') return 'coral'
  return 'violet'
})
</script>

<template>
  <span class="badge" :class="tone">{{ relation }}</span>
</template>

<style scoped>
.badge {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 8px;
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.badge.mint {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.badge.coral {
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}
.badge.violet {
  background: var(--dm-surface-violet-18);
  color: var(--dm-brand-purple);
}
</style>
