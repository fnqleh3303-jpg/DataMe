<!--
  WordHabitCard = 말습관 상세 카드 (Figma 226:838 / 231:1289)

  카드 껍데기(제목·요약)만 담당하고, 떠다니며 잡아 던질 수 있는 단어 구름은
  WordCloudField 가 그린다. (말습관 상세 화면 5-4 와 같은 구름을 공유한다)

  단어 색은 사용 횟수가 많은 순서대로 빨·주·노·초·파·남·보 7색을 쓴다.
-->
<script setup>
import WordCloudField from '@/components/word/WordCloudField.vue'

const props = defineProps({
  // [{ text, count, size, x, y, bold }] — x/y 는 구름 상자 기준 중심 위치(%)
  words: {
    type: Array,
    required: true,
  },
  summary: {
    type: String,
    required: true,
  },
  foot: {
    type: String,
    default: '',
  },
  // 구름 상자 높이(px)
  cloudHeight: {
    type: Number,
    default: 170,
  },
  // 구름 상자 폭(px). null 이면 카드 폭을 그대로 채운다
  cloudWidth: {
    type: Number,
    default: 300,
  },
  // 상세 화면 경로 (주면 제목 줄이 링크가 된다)
  to: {
    type: String,
    default: '',
  },
})
</script>

<template>
  <section class="card">
    <!-- to 를 주면 제목 줄 전체가 상세 화면으로 가는 링크가 된다 -->
    <component :is="props.to ? 'RouterLink' : 'header'" :to="props.to || undefined" class="head">
      <span>말습관 상세</span>
      <span class="arrow">→</span>
    </component>

    <WordCloudField
      :words="props.words"
      :width="props.cloudWidth"
      :height="props.cloudHeight"
      :count-size="8"
    />

    <p class="summary">{{ props.summary }}</p>
    <p v-if="props.foot" class="foot">{{ props.foot }}</p>
  </section>
</template>

<style scoped>
.card {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 20px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
}

.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.arrow {
  color: var(--dm-text-muted);
}

.summary {
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.foot {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
</style>
