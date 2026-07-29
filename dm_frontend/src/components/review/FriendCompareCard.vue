<!--
  FriendCompareCard = 친구인 나 (Figma 226:816)
  항목마다 막대 두 개 — 왼쪽(연한 색)은 전체 평균, 오른쪽(진한 색)은 친구 관계.

  막대 그룹에 마우스를 올리면 그 그룹의 두 막대가 진해진다.
  (막대 하나가 아니라 그룹 전체를 판정 영역으로 잡아 맞추기 쉽게 했다)
-->
<script setup>
defineProps({
  // 카드 제목 (관계에 따라 "친구인 나" / "연인인 나" …)
  title: {
    type: String,
    default: '친구인 나',
  },
  // [{ label, color, all, friend }] — all/friend 는 막대 높이(%), color 는 --dm-brand-* 이름
  groups: {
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
    <component :is="to ? 'RouterLink' : 'header'" :to="to || undefined" class="head">
      <span>{{ title }}</span>
      <span class="arrow">→</span>
    </component>

    <div class="bars">
      <div
        v-for="group in groups"
        :key="group.label"
        class="grp"
        :style="{ '--bar-color': `var(--dm-brand-${group.color})` }"
      >
        <div class="pair">
          <span class="bar all" :style="{ height: `${group.all}%` }" />
          <span class="bar friend" :style="{ height: `${group.friend}%` }" />
        </div>
        <span class="bar-label">{{ group.label }}</span>
      </div>
    </div>

    <p class="summary">{{ summary }}</p>
    <p v-if="foot" class="foot">{{ foot }}</p>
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

/*
  옆의 말습관 카드가 더 길어서 이 카드는 늘어난다.
  그때 남는 아래 공간을 그래프가 차지하도록 flex: 1 을 준다.
  (막대 높이는 %라서 영역이 커지면 막대도 같이 커진다)
*/
.bars {
  flex: 1;
  display: flex;
  align-items: stretch;
  justify-content: center;
  gap: 20px;
  min-height: 96px;
}

.grp {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  cursor: pointer;
}

.pair {
  flex: 1;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  gap: 6px;
  min-height: 72px;
  width: 100%;
}

.bar {
  width: 12px;
  border-radius: 3px 3px 0 0;
  background: var(--bar-color);
  transition:
    opacity 0.2s,
    filter 0.2s;
}
/* 전체 평균 막대는 연하게 */
.bar.all {
  opacity: 0.4;
}

/* 마우스를 올린 그룹만 진해진다 */
.grp:hover .bar {
  filter: brightness(0.9) saturate(1.15);
}
.grp:hover .bar.all {
  opacity: 0.65;
}
.grp:hover .bar-label {
  color: var(--dm-text-heading);
}

.bar-label {
  font-size: 10px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  transition: color 0.2s;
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

/* 카드 폭은 부모(TwoCol)가 정한다 — 4-3 은 488px, 프로필은 반반 */
</style>
