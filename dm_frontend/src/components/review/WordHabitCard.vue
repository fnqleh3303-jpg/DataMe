<!--
  WordHabitCard = 말습관 상세 카드 (Figma 226:838 / 231:1289)

  카드 껍데기(제목·요약)만 담당하고, 떠다니며 잡아 던질 수 있는 단어 구름은
  WordCloudField 가 그린다. (말습관 상세 화면 5-4 와 같은 구름을 공유한다)
  요약(summary)·꼬리말(foot)은 없으면 그 줄을 아예 그리지 않는다.

  단어 색은 사용 횟수가 많은 순서대로 빨·주·노·초·파·남·보 7색을 쓴다.

  limit 을 주면 카드 오른쪽 아래에 개수 고르기(30/20/10)가 붙는다.
  (제목 줄은 상세 화면으로 가는 링크라 그 안에 버튼을 두면 눌리는 곳이 겹친다)
  실제로 몇 개를 넘길지는 쓰는 쪽이 정하고(v-model:limit), 여기서는 버튼만 보여준다.
-->
<script setup>
import WordCloudField from '@/components/word/WordCloudField.vue'
import WordCountTabs from '@/components/word/WordCountTabs.vue'

const props = defineProps({
  // [{ text, count, size, x, y, bold }] — x/y 는 구름 상자 기준 중심 위치(%)
  words: {
    type: Array,
    required: true,
  },
  // 한 줄 요약 — 안 주면 구름만 보여준다 (프로필 카드는 상세 화면에서 읽게 두고 비운다)
  summary: {
    type: String,
    default: '',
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
  // 지금 고른 단어 수. 0 이면 개수 고르기를 보여주지 않는다
  limit: {
    type: Number,
    default: 0,
  },
})

const emit = defineEmits(['update:limit'])
</script>

<template>
  <section class="card">
    <!-- to 를 주면 제목 줄 전체가 상세 화면으로 가는 링크가 된다 (화살표는 오른쪽 끝) -->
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

    <p v-if="props.summary" class="summary">{{ props.summary }}</p>
    <p v-if="props.foot" class="foot">{{ props.foot }}</p>

    <!-- 개수 고르기는 카드 오른쪽 아래 (제목 줄 링크와 겹치지 않게) -->
    <div v-if="props.limit" class="tools">
      <WordCountTabs
        :model-value="props.limit"
        @update:model-value="emit('update:limit', $event)"
      />
    </div>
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

/* 카드 오른쪽 아래 조작부 */
.tools {
  display: flex;
  justify-content: flex-end;
  margin-top: auto;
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
