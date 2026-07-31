<!--
  SpectrumRadar = 6가지 대화 축을 보여주는 육각형 레이더 (Figma 226:745)

  ⚠️ 시안에서는 이 자리가 납작한 이미지 한 장이다.
     하지만 "꼭짓점에 마우스를 올리면 해당 속성이 강조돼야" 하고,
     점수가 바뀌면 모양도 바뀌어야 하므로 데이터로 그리는 인라인 SVG 로 만들었다.

  마우스를 올릴 영역은 축마다 부채꼴(삼각형) 히트 영역을 깔아 잡는다.
  작은 꼭짓점 점만 노리는 것보다 훨씬 맞추기 쉽다.
-->
<script setup>
import { computed } from 'vue'

const props = defineProps({
  // [{ key, label, score }] — 시계 방향으로 12시부터 배치된다
  metrics: {
    type: Array,
    required: true,
  },
  // 현재 강조 중인 축의 key (없으면 null)
  activeKey: {
    type: String,
    default: null,
  },
  /*
    기본값은 프로필·분석 화면의 작은 레이더(시안 230×202.4 ÷ 1.15).
    스펙트럼 상세 화면은 더 크고 링이 4개이며 축 이름이 붙으므로 값을 넘겨 쓴다.
  */
  width: { type: Number, default: 200 },
  height: { type: Number, default: 176 },
  radius: { type: Number, default: 76 },
  // 세로 중심 (축 이름이 위아래로 붙는 큰 레이더는 중심이 가운데가 아니다)
  centerY: { type: Number, default: null },
  // 안쪽부터 그리는 격자 육각형 비율
  rings: { type: Array, default: () => [0.4, 0.7, 1] },
  dotRadius: { type: Number, default: 2.5 },
  activeDotRadius: { type: Number, default: 5 },
  // 꼭짓점 밖에 축 이름을 표시할지
  showLabels: { type: Boolean, default: false },
  labelSize: { type: Number, default: 11 },
})

const emit = defineEmits(['hover'])

const WIDTH = computed(() => props.width)
const HEIGHT = computed(() => props.height)
const RADIUS = computed(() => props.radius)
const CENTER = computed(() => ({
  x: props.width / 2,
  y: props.centerY ?? props.height / 2,
}))
const GRID_RATIOS = computed(() => props.rings)

// deg: 12시가 -90도, 시계 방향으로 증가
function at(deg, ratio) {
  const rad = (deg * Math.PI) / 180
  return {
    x: CENTER.value.x + Math.cos(rad) * RADIUS.value * ratio,
    y: CENTER.value.y + Math.sin(rad) * RADIUS.value * ratio,
  }
}

function angleOf(index) {
  return -90 + index * 60
}

function toPath(points) {
  return points.map((p) => `${p.x.toFixed(2)},${p.y.toFixed(2)}`).join(' ')
}

// 격자 육각형들
const gridPolygons = computed(() =>
  GRID_RATIOS.value.map((ratio) =>
    toPath(props.metrics.map((_, index) => at(angleOf(index), ratio))),
  ),
)

// 꼭짓점 바깥에 놓는 축 이름 (showLabels 일 때만 쓴다)
const axisLabels = computed(() =>
  props.metrics.map((metric, index) => {
    const vertex = at(angleOf(index), 1)
    const dx = vertex.x - CENTER.value.x
    const dy = vertex.y - CENTER.value.y
    const len = Math.hypot(dx, dy) || 1
    const gap = props.labelSize + 15
    return {
      key: metric.key,
      label: metric.label,
      x: vertex.x + (dx / len) * gap,
      y: vertex.y + (dy / len) * gap,
      anchor: Math.abs(dx) < 1 ? 'middle' : dx > 0 ? 'start' : 'end',
    }
  }),
)

// 중심에서 각 꼭짓점으로 뻗는 축선
const spokes = computed(() =>
  props.metrics.map((metric, index) => ({
    key: metric.key,
    ...at(angleOf(index), 1),
  })),
)

// 점수로 만든 실제 데이터 도형
const dataPolygon = computed(() =>
  toPath(props.metrics.map((metric, index) => at(angleOf(index), metric.score / 100))),
)

// 데이터 꼭짓점 (마우스 올린 축은 크고 진하게)
const dataPoints = computed(() =>
  props.metrics.map((metric, index) => ({
    key: metric.key,
    label: metric.label,
    score: metric.score,
    ...at(angleOf(index), metric.score / 100),
  })),
)

// 축마다 깔아두는 부채꼴 히트 영역 (보이지 않음)
const sectors = computed(() =>
  props.metrics.map((metric, index) => {
    const center = `${CENTER.value.x},${CENTER.value.y}`
    const from = at(angleOf(index) - 30, 1)
    const to = at(angleOf(index) + 30, 1)
    return {
      key: metric.key,
      label: metric.label,
      points: `${center} ${toPath([from, to])}`,
    }
  }),
)
</script>

<template>
  <svg
    class="radar"
    :viewBox="`0 0 ${WIDTH} ${HEIGHT}`"
    :style="{ width: `${WIDTH}px`, height: `${HEIGHT}px` }"
    role="img"
    aria-label="6가지 대화 축 레이더 차트"
    @mouseleave="emit('hover', null)"
  >
    <!-- 안쪽 육각형은 옅게 채운다 -->
    <polygon class="grid-fill" :points="gridPolygons[0]" />

    <polygon v-for="(points, i) in gridPolygons" :key="`grid-${i}`" class="grid" :points="points" />

    <line
      v-for="spoke in spokes"
      :key="`spoke-${spoke.key}`"
      class="spoke"
      :x1="CENTER.x"
      :y1="CENTER.y"
      :x2="spoke.x"
      :y2="spoke.y"
    />

    <polygon class="data" :points="dataPolygon" />

    <!-- 축 이름 (큰 레이더에서만) -->
    <text
      v-for="item in showLabels ? axisLabels : []"
      :key="`label-${item.key}`"
      class="axis-label"
      :class="{ active: item.key === activeKey }"
      :x="item.x"
      :y="item.y"
      :text-anchor="item.anchor"
      :font-size="labelSize"
      dominant-baseline="middle"
    >
      {{ item.label }}
    </text>

    <circle
      v-for="point in dataPoints"
      :key="`dot-${point.key}`"
      class="dot"
      :class="{ active: point.key === activeKey }"
      :cx="point.x"
      :cy="point.y"
      :r="point.key === activeKey ? activeDotRadius : dotRadius"
    />

    <!-- 히트 영역은 맨 위에 (보이지 않지만 마우스를 받는다) -->
    <polygon
      v-for="sector in sectors"
      :key="`hit-${sector.key}`"
      class="hit"
      :points="sector.points"
      @mouseenter="emit('hover', sector.key)"
    >
      <title>{{ sector.label }}</title>
    </polygon>
  </svg>
</template>

<style scoped>
/* 축 이름 — 보고 있는 축만 대표색으로 */
.axis-label {
  fill: var(--dm-text-muted);
  transition: fill 0.2s;
}
.axis-label.active {
  fill: var(--dm-brand-purple);
  font-weight: 700;
}

/* 실제 크기는 inline style 로 들어온다 (기본은 작은 레이더) */
.radar {
  display: block;
  flex-shrink: 0;
}

.grid-fill {
  fill: var(--dm-surface-violet-16);
}

.grid {
  fill: none;
  stroke: var(--dm-border-violet-40);
  stroke-width: 1;
}

/* 축선은 항상 같은 모습 — 강조는 꼭짓점(점)만 한다 */
.spoke {
  stroke: var(--dm-border-violet-40);
  stroke-width: 1;
}

/* 데이터 육각형 — 검정 대신 그래프 팔레트의 진보라로 (연보라 채움과 한 계열) */
.data {
  fill: var(--dm-surface-violet-16);
  stroke: var(--dm-brand-purple);
  stroke-width: 1.5;
}

.dot {
  fill: var(--dm-brand-purple);
  transition:
    fill 0.2s,
    r 0.2s;
}
/* 보고 있는 꼭짓점은 코랄로 또렷하게 */
.dot.active {
  fill: var(--dm-brand-coral);
}

.hit {
  fill: transparent;
  cursor: pointer;
}
</style>
