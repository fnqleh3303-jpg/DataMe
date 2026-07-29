<!--
  RoleAccordion = 대화 속 역할 (Figma 226:720)

  ⚠️ 시안에는 접힌 상태만 있고 펼쳤을 때 보여줄 내용이 정의돼 있지 않다.
     그래서 지금은 화살표만 있는 표시 전용 카드로 둔다.
     펼침 내용이 정해지면 button 으로 바꾸고 v-if 로 본문을 붙이면 된다.
-->
<script setup>
import iconChevron from '@/assets/icons/chevron-down.svg'

defineProps({
  // 분석으로 나온 역할 이름
  role: {
    type: String,
    required: true,
  },
  // 역할 설명 한 줄 (없으면 표시하지 않는다)
  description: {
    type: String,
    default: '',
  },
})
</script>

<template>
  <section class="card" :class="{ 'with-desc': description }">
    <div class="text">
      <p class="label">대화 속 역할</p>
      <p class="role">{{ role }}</p>
      <p v-if="description" class="desc">{{ description }}</p>
    </div>
    <img :src="iconChevron" alt="" class="chevron" />
  </section>
</template>

<style scoped>
.card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  /* 시안은 내용보다 높이가 넉넉하다 — 여백째로 맞춘다 */
  min-height: 100px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-50);
  border-radius: 12px;
  background: var(--dm-gradient-role);
}

.text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.label {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.role {
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

/* 설명이 붙으면 시안(169.53 ÷ 1.3672)만큼 더 넉넉하게 */
.card.with-desc {
  min-height: 124px;
}
.desc {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--dm-text-muted);
}

.chevron {
  display: block;
  flex-shrink: 0;
  width: 16px;
  height: 16px;
}
</style>
