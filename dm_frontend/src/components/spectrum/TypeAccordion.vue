<!--
  TypeAccordion = 유형 설명 아코디언 (Figma 234:840)

  축마다 카드 하나. 세부 분포(rows)가 있는 축만 펼칠 수 있고,
  펼치면 제목이 "OO 상세" 로 바뀌며 유형별 비율 막대가 보인다.
  접힌 축은 "OO형에 가까워요" 힌트를 옆에 보여준다. (시안과 동일)

  막대 폭에 트랜지션을 걸어, 관계 필터를 바꿔 분포가 달라질 때 부드럽게 이어진다.
-->
<script setup>
import { ref } from 'vue'
import iconChevron from '@/assets/icons/chevron-down.svg'

const props = defineProps({
  // [{ key, label, near, rows: [{ label, pct, desc }] }]
  items: {
    type: Array,
    required: true,
  },
})

// 처음엔 세부 분포가 있는 첫 축을 펼쳐 둔다
const openKey = ref(props.items.find((item) => item.rows?.length)?.key ?? null)

function toggle(item) {
  if (!item.rows?.length) return
  openKey.value = openKey.value === item.key ? null : item.key
}
</script>

<template>
  <ul class="list">
    <li v-for="item in items" :key="item.key" class="acc" :class="{ open: openKey === item.key }">
      <component
        :is="item.rows?.length ? 'button' : 'div'"
        class="head"
        :type="item.rows?.length ? 'button' : undefined"
        :aria-expanded="item.rows?.length ? openKey === item.key : undefined"
        @click="toggle(item)"
      >
        <span class="head-left">
          <span class="title">{{ openKey === item.key ? `${item.label} 상세` : item.label }}</span>
          <span v-if="openKey !== item.key && item.near" class="near">{{ item.near }}</span>
        </span>
        <img :src="iconChevron" alt="" class="chevron" :class="{ up: openKey === item.key }" />
      </component>

      <div v-if="openKey === item.key" class="body">
        <div v-for="row in item.rows" :key="row.label" class="row">
          <div class="row-top">
            <span class="row-label">{{ row.label }}</span>
            <span class="row-pct">{{ row.pct }}%</span>
          </div>
          <div class="track">
            <div class="fill" :style="{ width: `${row.pct}%` }" />
          </div>
          <p class="row-desc">{{ row.desc }}</p>
        </div>
      </div>
    </li>
  </ul>
</template>

<style scoped>
.list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.acc {
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  overflow: hidden;
}
/* 펼친 카드는 조금 더 또렷하게 (시안 그대로) */
.acc.open {
  background: var(--dm-surface-white-65);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
  padding: 14px 16px;
  border: none;
  background: transparent;
  text-align: left;
}
button.head {
  cursor: pointer;
}

.head-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}
.title {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  white-space: nowrap;
}
.near {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
}

.chevron {
  display: block;
  flex-shrink: 0;
  width: 14px;
  height: 14px;
  transition: transform 0.2s;
}
.chevron.up {
  transform: rotate(180deg);
}

.body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
  border-top: 1px solid var(--dm-border-violet-35);
}

.row {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.row-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  white-space: nowrap;
}
.row-label {
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.row-pct {
  font-size: 13px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.track {
  height: 6px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
.fill {
  height: 6px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  /* 관계 필터를 바꾸면 분포가 달라지므로 폭이 부드럽게 이어지게 한다 */
  transition: width 0.65s cubic-bezier(0.4, 0, 0.2, 1);
}

@media (prefers-reduced-motion: reduce) {
  .fill {
    transition: none;
  }
}

.row-desc {
  font-size: 12px;
  line-height: 18px;
  color: var(--dm-text-muted);
}
</style>
