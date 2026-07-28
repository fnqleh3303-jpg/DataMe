<!--
  DiscoveryCard = 새로운 발견 (Figma 226:716)
  브랜드 3색(보라 → 민트 → 코랄) 그라데이션 위에 분석 결과 한 줄을 크게 보여준다.
-->
<script setup>
defineProps({
  // 분석에서 나온 문장 (백엔드 연결 시 이 값만 바뀐다)
  headline: {
    type: String,
    required: true,
  },
})
</script>

<template>
  <section class="card">
    <p class="label">새로운 발견</p>
    <p class="headline">{{ headline }}</p>
    <p class="note">이 데이터에서 나타난 경향이에요. 대화 맥락에 따라 다를 수 있어요.</p>
  </section>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  /* 시안(162.15 ÷ 1.15) 기준. 문구가 길어지면 늘어난다 */
  min-height: 141px;
  padding: 24px;
  border-radius: 16px;
  background: var(--dm-gradient-discovery);
}

.label {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: #fff;
}

.headline {
  font-size: 18px;
  font-weight: 700;
  line-height: 26px;
  color: #fff;
}

.note {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-on-brand-sub);
}
</style>
