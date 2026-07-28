<!--
  AnalysisScopeCard = 분석에 포함될 대화 정보를 요약해서 보여주는 카드

  ⚠️ 값 자체는 아직 더미다.
  나중에 파일을 실제로 분석하면, 부모가 scope prop 으로 값을 내려주기만 하면 된다.
-->
<script setup>
defineProps({
  // { participants, period, messageCount, excluded } 형태
  scope: {
    type: Object,
    required: true,
  },
})
</script>

<template>
  <section>
    <h2 class="title">분석 범위를 확인해 주세요</h2>
    <p class="desc">분석에 포함될 대화 정보를 확인하고 동의하면 분석을 시작합니다.</p>

    <dl class="card">
      <div class="row">
        <dt>참여자</dt>
        <dd>{{ scope.participants }}</dd>
      </div>
      <div class="row">
        <dt>기간</dt>
        <dd>{{ scope.period }}</dd>
      </div>
      <div class="row">
        <dt>메시지 수</dt>
        <dd>{{ scope.messageCount }}</dd>
      </div>
      <div class="row">
        <dt>제외 구간</dt>
        <dd>{{ scope.excluded }}</dd>
      </div>
    </dl>

    <p class="note">분석에 사용된 원본 대화는 서버에 저장되지 않습니다.</p>
  </section>
</template>

<style scoped>
.title {
  font-size: 21.6px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.desc {
  margin-top: 16px;
  font-size: 15.6px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.card {
  display: flex;
  flex-direction: column;
  gap: 14.4px;
  margin: 16px 0 0;
  padding: 19.2px;
  box-shadow: inset 0 0 0 1.2px var(--dm-border-violet-40);
  border-radius: var(--dm-radius-lg);
  background: var(--dm-surface-violet-12);
  font-size: 15.6px;
  line-height: var(--dm-lh-tight);
}

.row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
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

.note {
  margin-top: 19.2px;
  font-size: 14.4px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
</style>
