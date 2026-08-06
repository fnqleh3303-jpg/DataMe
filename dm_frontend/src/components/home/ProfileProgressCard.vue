<!--
  ProfileProgressCard = "내 프로필 완성도" (오른쪽 레일)
  시안: design_handoff_home_layout (레일 2번)

  시안 배치
    "1 / 5" 28px/800 + "관계 채움" 12.5px
    → 7px 게이지 (보라 → 진보라)
    → 관계 5개를 가로 wrap 칩 목록 (gap 6px 14px)
       채운 곳은 채운 점, 빈 곳은 보더만 있는 점 + 옅은 글씨
    → CTA (outline pill) — "연인 대화 올리기" / 다 채우면 "프로필 갱신하기"

  CTA 를 누르면 그 관계가 골라진 채로 업로드가 열린다 (upload 이벤트에 코드를 실어 올린다).
-->
<script setup>
import { computed } from 'vue'
import HomeCard from '@/components/home/HomeCard.vue'

const props = defineProps({
  // [{ key, name, filled, relationType }] — 종합은 빼고 실제 관계만
  relations: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
})

const emit = defineEmits(['upload'])

const filledCount = computed(() => props.relations.filter((item) => item.filled).length)
const total = computed(() => props.relations.length || 5)
const fillPct = computed(() => `${(filledCount.value / total.value) * 100}%`)
const allComplete = computed(
  () => props.relations.length > 0 && filledCount.value === props.relations.length,
)

// 아직 안 채운 관계 중 첫 번째 (버튼 문구와 미리 고를 관계에 쓴다)
const firstEmpty = computed(() => props.relations.find((item) => !item.filled) ?? null)

const ctaLabel = computed(() => {
  if (allComplete.value) return '새 대화로 프로필 갱신하기'
  if (firstEmpty.value) return `${firstEmpty.value.name} 대화 올리기`
  return '대화 올리기'
})

function onUpload() {
  emit('upload', allComplete.value ? '' : (firstEmpty.value?.relationType ?? ''))
}
</script>

<template>
  <HomeCard title="내 프로필 완성도" action-label="프로필 보기" action-to="/profile" rail>
    <p v-if="loading" class="empty">관계별 프로필을 확인하고 있어요…</p>

    <template v-else>
      <!-- 개수 (시안 28px/800) -->
      <p class="count">
        <span class="filled">{{ filledCount }}</span>
        <span class="total">/ {{ total }}</span>
        <span class="unit">관계 채움</span>
      </p>

      <div class="gauge">
        <div class="gauge-fill" :style="{ width: fillPct }" />
      </div>

      <!--
        관계별 상태 — 채운 곳은 채운 점, 안 채운 곳은 빈 점으로만 구분한다.
        글씨로 "비어 있음"을 덧붙이면 목록이 시끄러워서, 상태는 title 로 남겼다.
      -->
      <ul class="relations">
        <li
          v-for="item in relations"
          :key="item.key"
          class="relation"
          :title="`${item.name} — ${item.filled ? '분석 완료' : '아직 안 올렸어요'}`"
        >
          <span class="dot" :class="{ on: item.filled }" aria-hidden="true" />
          <span class="name" :class="{ dim: !item.filled }">{{ item.name }}</span>
        </li>
      </ul>

      <button type="button" class="cta" @click="onUpload">{{ ctaLabel }}</button>
    </template>
  </HomeCard>
</template>

<style scoped>
.count {
  display: flex;
  align-items: baseline;
  gap: 4px;
}
.filled {
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1;
  color: var(--dm-brand-purple);
}
.total {
  font-size: 15px;
  font-weight: 600;
  line-height: 1;
  color: var(--dm-text-muted);
}
.unit {
  margin-left: 4px;
  font-size: 12.5px;
  line-height: 1;
  color: var(--dm-text-muted);
}

/* 시안 게이지 7px — 보라에서 진보라로 */
.gauge {
  height: 7px;
  border-radius: 999px;
  background: rgba(184, 166, 232, 0.25);
  overflow: hidden;
}
.gauge-fill {
  height: 7px;
  border-radius: 999px;
  background: linear-gradient(to right, #b8a6e8, var(--dm-brand-purple));
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}

/* 가로로 흐르는 칩 목록 (시안 gap 6px 14px) */
.relations {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  list-style: none;
  /* ul 의 브라우저 기본 왼쪽 패딩(40px)을 지운다 */
  padding-left: 0;
}
.relation {
  display: flex;
  align-items: center;
  gap: 6px;
}
/* 채운 관계는 채운 점(8px), 안 채운 관계는 보더만 */
.dot {
  width: 8px;
  height: 8px;
  flex-shrink: 0;
  border-radius: 50%;
  background: transparent;
  box-shadow: inset 0 0 0 1.5px var(--dm-border-violet-45);
}
.dot.on {
  background: var(--dm-brand-purple);
  box-shadow: none;
}
.name {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.name.dim {
  color: var(--dm-text-muted);
}

/* 시안: outline pill (레일은 그라데이션 버튼을 쓰지 않는다) */
.cta {
  margin-top: auto;
  width: 100%;
  padding: 11px 16px;
  border: 1px solid var(--dm-border-violet-45);
  border-radius: var(--dm-radius-pill);
  background: var(--dm-surface-white-60);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  cursor: pointer;
  transition:
    background 0.2s,
    border-color 0.2s;
}
.cta:hover {
  background: var(--dm-white-90);
  border-color: var(--dm-brand-purple);
}

.empty {
  font-size: 13px;
  line-height: 1.6;
  color: var(--dm-text-muted);
}

@media (prefers-reduced-motion: reduce) {
  .gauge-fill {
    transition: none;
  }
}
</style>
