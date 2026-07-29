<!--
  WordFrequencyChart = 자주 쓰는 단어를 막대로 보여준다

  orientation
    'vertical'   세로 막대 — 왼쪽 y축에 횟수 눈금, 막대에 마우스를 올리면
                 마우스 위치에 정확한 횟수가 뜬다
    'horizontal' 가로 막대 — 순위·단어·막대·횟수 한 줄 (시안 235:854 TopWords 구성)
-->
<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  // [{ text, count }]
  words: {
    type: Array,
    required: true,
  },
  orientation: {
    type: String,
    default: 'vertical', // 'vertical' | 'horizontal'
  },
  height: {
    type: Number,
    default: 340,
  },
  // 세로 막대 하나의 폭(px). 마우스를 올리면 여기서 8px 더 굵어진다
  barWidth: {
    type: Number,
    default: 18,
  },
})

const sorted = computed(() => [...props.words].sort((a, b) => b.count - a.count))

/*
  y축 눈금을 사람이 읽기 좋은 값으로 끊는다.
  1240 → 간격 250 → 0 / 250 / 500 / 750 / 1000 / 1250
*/
const scale = computed(() => {
  const max = sorted.value[0]?.count || 1
  const rough = max / 5
  const magnitude = 10 ** Math.floor(Math.log10(rough))
  const norm = rough / magnitude
  const step = (norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 2.5 ? 2.5 : norm <= 5 ? 5 : 10) * magnitude
  const top = Math.ceil(max / step) * step
  const ticks = []
  for (let value = 0; value <= top + 1e-9; value += step) ticks.push(value)
  return { top, ticks }
})

const bars = computed(() =>
  sorted.value.map((word, index) => ({
    ...word,
    rank: index + 1,
    // 세로는 눈금 최댓값 기준, 가로는 1위 기준
    ratio: (word.count / scale.value.top) * 100,
    barRatio: (word.count / (sorted.value[0]?.count || 1)) * 100,
  })),
)

// ── 마우스 위치에 뜨는 툴팁 ─────────────────────
// 막대 위에 있을 때만 뜬다 (막대 사이 빈칸에서는 안 뜬다)
const plotRef = ref(null)
const tip = ref(null)

function onBarMove(event, word) {
  const box = plotRef.value?.getBoundingClientRect()
  if (!box) return
  tip.value = {
    x: Math.min(Math.max(event.clientX - box.left, 36), box.width - 36),
    y: event.clientY - box.top,
    text: `${word.text} ${word.count.toLocaleString('ko-KR')}회`,
  }
}

function hideTip() {
  tip.value = null
}
</script>

<template>
  <!-- ── 세로 막대 ───────────────────────────── -->
  <div
    v-if="orientation === 'vertical'"
    class="vchart"
    :style="{ height: `${height}px` }"
    @pointerleave="hideTip"
  >
    <!-- y축 눈금 -->
    <div class="yaxis">
      <span
        v-for="tick in scale.ticks"
        :key="tick"
        class="ytick"
        :style="{ bottom: `${(tick / scale.top) * 100}%` }"
      >
        {{ tick.toLocaleString('ko-KR') }}
      </span>
    </div>

    <div ref="plotRef" class="plot">
      <!-- 눈금선 -->
      <span
        v-for="tick in scale.ticks"
        :key="`line-${tick}`"
        class="gridline"
        :class="{ base: tick === 0 }"
        :style="{ bottom: `${(tick / scale.top) * 100}%` }"
      />

      <div class="bars">
        <div v-for="word in bars" :key="word.text" class="bar-slot">
          <!-- 폭을 CSS 변수로 넘겨야 :hover 에서 넓힐 수 있다 -->
          <span
            class="bar"
            :style="{ height: `${word.ratio}%`, '--bar-w': `${barWidth}px` }"
            :title="`${word.text} ${word.count}회`"
            @pointermove="onBarMove($event, word)"
            @pointerleave="hideTip"
          />
        </div>
      </div>

      <!-- 마우스를 따라다니는 툴팁 -->
      <span v-if="tip" class="tip" :style="{ left: `${tip.x}px`, top: `${tip.y}px` }">
        {{ tip.text }}
      </span>
    </div>

    <div class="xlabels">
      <span v-for="word in bars" :key="`x-${word.text}`" class="xlabel">{{ word.text }}</span>
    </div>
  </div>

  <!-- ── 가로 막대 ───────────────────────────── -->
  <div v-else class="hchart" :style="{ height: `${height}px` }">
    <div v-for="word in bars" :key="word.text" class="h-item">
      <span class="h-rank">{{ word.rank }}</span>
      <span class="h-word">{{ word.text }}</span>
      <div class="h-track">
        <div class="h-fill" :style="{ width: `${word.barRatio}%` }" />
      </div>
      <span class="h-count">{{ word.count }}회</span>
    </div>
  </div>
</template>

<style scoped>
/* ── 세로 막대 ─────────────────────────────── */
.vchart {
  position: relative;
  display: grid;
  /* 왼쪽 y축 눈금 자리 + 아래 단어 이름 자리 */
  grid-template-columns: 40px 1fr;
  grid-template-rows: 1fr 20px;
  column-gap: 8px;
  padding: 10px 0;
}

.yaxis {
  position: relative;
  grid-area: 1 / 1;
}
.ytick {
  position: absolute;
  right: 0;
  /* 눈금선과 글자의 가운데를 맞춘다 */
  transform: translateY(50%);
  font-size: 10px;
  line-height: 1;
  color: var(--dm-text-muted);
  white-space: nowrap;
}

.plot {
  position: relative;
  grid-area: 1 / 2;
}

.gridline {
  position: absolute;
  left: 0;
  right: 0;
  height: 1px;
  background: var(--dm-border-violet-40);
  opacity: 0.5;
}
/* 맨 아래 축은 조금 더 진하게 */
.gridline.base {
  opacity: 1;
}

.bars {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: flex-end;
}
.bar-slot {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.bar {
  width: var(--bar-w);
  border-radius: 4px 4px 0 0;
  background: linear-gradient(to top, var(--dm-brand-coral), var(--dm-brand-purple));
  transition:
    height 0.5s cubic-bezier(0.22, 1, 0.36, 1),
    width 0.18s ease-out,
    filter 0.18s ease-out;
}
/* 막대 위에 마우스를 올리면 굵어지고 색이 진해진다 */
.bar:hover {
  width: calc(var(--bar-w) + 8px);
  filter: brightness(0.86) saturate(1.35);
}

.tip {
  position: absolute;
  /* 마우스 바로 위에 뜬다 */
  transform: translate(-50%, -140%);
  padding: 5px 9px;
  border-radius: 6px;
  background: var(--dm-text-heading);
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: #fff;
  white-space: nowrap;
  pointer-events: none;
}

.xlabels {
  grid-area: 2 / 2;
  display: flex;
  align-items: center;
}
.xlabel {
  flex: 1;
  min-width: 0;
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ── 가로 막대 ─────────────────────────────── */
.hchart {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 10px;
  overflow-y: auto;
}
.h-item {
  display: flex;
  align-items: center;
  gap: 12px;
  white-space: nowrap;
}
.h-rank {
  width: 16px;
  flex-shrink: 0;
  font-size: 13px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
}
.h-word {
  width: 64px;
  flex-shrink: 0;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
}
.h-track {
  flex: 1;
  min-width: 0;
  height: 8px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
.h-fill {
  height: 8px;
  border-radius: 999px;
  background: var(--dm-gradient-brand);
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
.h-count {
  width: 52px;
  flex-shrink: 0;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: right;
}

@media (prefers-reduced-motion: reduce) {
  .bar,
  .h-fill {
    transition: none;
  }
  /* 폭이 갑자기 튀는 대신 색만 진해지게 */
  .bar:hover {
    width: var(--bar-w);
  }
}
</style>
