<!--
  AiCommentCard = AI 한마디 (Figma 231:1191)
  분석 결과 화면의 "새로운 발견" 카드와 같은 3색 그라데이션을 쓴다.
-->
<script setup>
defineProps({
  // AI 가 붙여준 유형 이름
  title: { type: String, required: true },
  // 설명 한 문장
  description: { type: String, required: true },
})
</script>

<template>
  <section class="card">
    <p class="label">AI 한마디</p>
    <div class="row">
      <p class="title">{{ title }}</p>
      <p class="desc">{{ description }}</p>
    </div>
  </section>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 24px;
  border-radius: 16px;
  background: var(--dm-gradient-discovery);
}

.label {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: #fff;
}

.row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}

.title {
  flex-shrink: 0;
  width: 213px;
  font-size: 22px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: #fff;
}

.desc {
  flex: 1;
  min-width: 0;
  max-width: 557px;
  font-size: 14px;
  line-height: 22px;
  color: var(--dm-text-on-brand-faint);
}

@media (max-width: 720px) {
  .row {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .title {
    width: auto;
  }
}
</style>
