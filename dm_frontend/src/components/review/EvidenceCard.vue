<!--
  EvidenceCard = 분석 근거 (Figma 226:726)
  "무엇을 근거로 이렇게 판단했는지" 를 항목별로 보여준다.
-->
<script setup>
defineProps({
  // [{ label, value }] 형태
  rows: {
    type: Array,
    required: true,
  },
})
</script>

<template>
  <section class="card">
    <h2 class="title">분석 근거</h2>
    <dl class="rows">
      <div v-for="row in rows" :key="row.label" class="row">
        <dt>{{ row.label }}</dt>
        <dd>{{ row.value }}</dd>
      </div>
    </dl>
  </section>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
}

.title {
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.rows {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
}

.row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.row dt {
  color: var(--dm-text-muted);
}
.row dd {
  margin: 0;
  font-weight: 500;
  color: var(--dm-text-heading);
  text-align: right;
}
</style>
