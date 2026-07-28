<!--
  WordHabitCard = 말습관 상세 (Figma 226:838)

  단어 색은 사용 횟수가 많은 순서대로 빨·주·노·초·파·남·보 7색을 쓴다.
  한 색이 맡는 단어 수는 ceil(단어수 / 7) 로 자동 계산한다.
    · 단어 7개  → 한 색에 1개씩 (지금 상태)
    · 단어 14개 → 한 색에 2개씩
  즉 단어가 늘어나도 무지개 순서는 그대로 유지된다.

  단어는 이렇게 움직인다.
    1. 가만히 두면 제자리에서 천천히 떠다닌다 (CSS 애니메이션)
    2. 마우스를 올리면 그 단어만 멈춘다
    3. 잡아서 끌 수 있고, 세게 던지면 관성으로 날아가 벽에 튕긴다
    4. 날아가다 다른 단어를 만나면 밀어낸다 (큰 글자가 작은 글자를 더 세게 민다)

  3·4 는 아래 "물리" 부분의 간단한 시뮬레이션이 담당한다.
  단어를 사각형으로 보고 겹치면 밀어내는 방식이라 글자끼리 겹쳐 보이지 않는다.

  위치·크기는 시안의 절대 좌표를 %로 옮긴 값이다. (기준 박스 300×170)
-->
<script setup>
import { onBeforeUnmount, ref } from 'vue'

// 기준 박스 (시안 345×195.5 ÷ 1.15)
const BOX_W = 300
const BOX_H = 170

// x / y 는 단어 중심의 위치(%), size 는 글자 크기(px)
const rawWords = [
  { text: '근데', count: 1240, size: 30, x: 61.9, y: 22.8 },
  { text: '진짜', count: 986, size: 24, x: 23.9, y: 49.3 },
  { text: '약간', count: 754, size: 18, x: 80, y: 57.8 },
  { text: '아니', count: 621, size: 16, x: 19.9, y: 18.2 },
  { text: 'ㅋㅋ', count: 543, size: 15, x: 55, y: 81.5 },
  { text: '오늘', count: 305, size: 12, x: 9.9, y: 82.3 },
  { text: '그냥', count: 280, size: 11, x: 85, y: 17.4 },
]

// 빨주노초파남보 = 7단계
const RAINBOW_STEPS = 7
// 떠다니는 궤적 4종을 돌려 쓴다 (전부 같은 방향으로 움직이면 어색하다)
const FLOAT_VARIANTS = 4

// 사용량 내림차순으로 정렬해 색을 배정한다. 이 순서가 아래 모든 배열의 기준이 된다.
const WORDS = (() => {
  const sorted = [...rawWords].sort((a, b) => b.count - a.count)
  const perColor = Math.ceil(sorted.length / RAINBOW_STEPS)

  return sorted.map((word, index) => ({
    ...word,
    color: `var(--dm-rainbow-${Math.min(RAINBOW_STEPS, Math.floor(index / perColor) + 1)})`,
    variant: index % FLOAT_VARIANTS,
    // 단어마다 속도·시작 시점을 조금씩 다르게 (무작위 대신 순서로 정해 항상 같게)
    duration: `${5.5 + (index % 3) * 0.9}s`,
    delay: `${index * -0.7}s`,
    // 원래 자리(박스 기준 px)
    baseX: (word.x / 100) * BOX_W,
    baseY: (word.y / 100) * BOX_H,
  }))
})()

// ── 물리 ────────────────────────────────────────
// 속도 단위는 px/ms
const FRICTION = 0.94 // 16.67ms 마다 남는 속도 비율
const WALL_BOUNCE = 0.72 // 벽에 튕길 때 남는 속도
const WORD_BOUNCE = 0.6 // 단어끼리 부딪힐 때 남는 속도
const MAX_SPEED = 2.5 // 너무 빨라지지 않게
const SLEEP_SPEED = 0.01 // 이보다 느려지면 멈춘 것으로 본다

// 화면에 그려지는 위치 (원래 자리에서 얼마나 옮겨졌는지, px)
const positions = ref(WORDS.map(() => ({ x: 0, y: 0 })))
// 시뮬레이션 값 — 매 프레임 바뀌므로 반응형으로 두지 않는다
const bodies = WORDS.map((word) => ({
  vx: 0,
  vy: 0,
  halfW: 20,
  halfH: 14,
  // 글자가 클수록 무거워서 작은 글자를 더 잘 밀어낸다
  mass: word.size,
}))

const cloudRef = ref(null)
const anchorRefs = ref([])
// 시뮬레이션이 도는 동안엔 떠다니기를 멈춘다 (겹침 판정이 어긋나지 않게)
const busy = ref(false)
const draggingIndex = ref(null)

let frameId = null
let lastTime = 0
let drag = null
const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

// 단어마다 실제 렌더된 크기를 재둔다 (겹침 판정에 쓴다)
function measure() {
  const elements = anchorRefs.value
  elements.forEach((element, index) => {
    if (!element) return
    const rect = element.getBoundingClientRect()
    bodies[index].halfW = rect.width / 2
    bodies[index].halfH = rect.height / 2
  })
}

function clamp(value, min, max) {
  if (min > max) return (min + max) / 2
  return Math.min(Math.max(value, min), max)
}

// 벽에 부딪히면 되돌려 놓고 튕긴다
function collideWall(index) {
  const word = WORDS[index]
  const body = bodies[index]
  const position = positions.value[index]

  const minX = body.halfW - word.baseX
  const maxX = BOX_W - body.halfW - word.baseX
  const minY = body.halfH - word.baseY
  const maxY = BOX_H - body.halfH - word.baseY

  if (position.x < minX) {
    position.x = minX
    body.vx = Math.abs(body.vx) * WALL_BOUNCE
  } else if (position.x > maxX) {
    position.x = maxX
    body.vx = -Math.abs(body.vx) * WALL_BOUNCE
  }
  if (position.y < minY) {
    position.y = minY
    body.vy = Math.abs(body.vy) * WALL_BOUNCE
  } else if (position.y > maxY) {
    position.y = maxY
    body.vy = -Math.abs(body.vy) * WALL_BOUNCE
  }
}

// 두 단어가 겹치면 덜 파묻힌 축으로 밀어내고 속도를 주고받는다
function collidePair(a, b) {
  const bodyA = bodies[a]
  const bodyB = bodies[b]
  const posA = positions.value[a]
  const posB = positions.value[b]

  const dx = WORDS[b].baseX + posB.x - (WORDS[a].baseX + posA.x)
  const dy = WORDS[b].baseY + posB.y - (WORDS[a].baseY + posA.y)
  const overlapX = bodyA.halfW + bodyB.halfW - Math.abs(dx)
  const overlapY = bodyA.halfH + bodyB.halfH - Math.abs(dy)
  if (overlapX <= 0 || overlapY <= 0) return

  // 잡고 있는 단어는 밀리지 않는다 (무게가 무한한 것처럼)
  const fixedA = draggingIndex.value === a
  const fixedB = draggingIndex.value === b
  if (fixedA && fixedB) return

  const axis = overlapX < overlapY ? 'x' : 'y'
  const overlap = axis === 'x' ? overlapX : overlapY
  const sign = (axis === 'x' ? dx : dy) < 0 ? -1 : 1
  const key = axis === 'x' ? 'x' : 'y'
  const vKey = axis === 'x' ? 'vx' : 'vy'

  // 위치 분리
  if (fixedA) {
    posB[key] += sign * overlap
  } else if (fixedB) {
    posA[key] -= sign * overlap
  } else {
    const total = bodyA.mass + bodyB.mass
    posA[key] -= sign * overlap * (bodyB.mass / total)
    posB[key] += sign * overlap * (bodyA.mass / total)
  }

  // 속도 교환
  const uA = bodyA[vKey]
  const uB = bodyB[vKey]
  if (fixedA) {
    // 무한 질량과의 충돌 극한값
    bodyB[vKey] = (2 * uA - uB) * WORD_BOUNCE
  } else if (fixedB) {
    bodyA[vKey] = (2 * uB - uA) * WORD_BOUNCE
  } else {
    const total = bodyA.mass + bodyB.mass
    bodyA[vKey] = (((bodyA.mass - bodyB.mass) * uA + 2 * bodyB.mass * uB) / total) * WORD_BOUNCE
    bodyB[vKey] = (((bodyB.mass - bodyA.mass) * uB + 2 * bodyA.mass * uA) / total) * WORD_BOUNCE
  }
}

function step(now) {
  const dt = Math.min(now - lastTime, 32) || 16
  lastTime = now
  const decay = FRICTION ** (dt / 16.67)

  WORDS.forEach((_, index) => {
    if (draggingIndex.value === index) return
    const body = bodies[index]
    const position = positions.value[index]

    body.vx *= decay
    body.vy *= decay
    position.x += body.vx * dt
    position.y += body.vy * dt
    collideWall(index)
  })

  for (let a = 0; a < WORDS.length; a += 1) {
    for (let b = a + 1; b < WORDS.length; b += 1) {
      collidePair(a, b)
    }
  }

  // 밀려나면서 벽을 넘어갈 수 있으니 벽 보정을 한 번 더 (벽이 항상 마지막 판정)
  WORDS.forEach((_, index) => {
    if (draggingIndex.value === index) return
    collideWall(index)
  })

  // 잡고 있지도 않고 전부 느려졌으면 시뮬레이션을 멈춘다
  const moving = bodies.some(
    (body) => Math.abs(body.vx) > SLEEP_SPEED || Math.abs(body.vy) > SLEEP_SPEED,
  )
  if (draggingIndex.value === null && !moving) {
    bodies.forEach((body) => {
      body.vx = 0
      body.vy = 0
    })
    frameId = null
    busy.value = false
    return
  }
  frameId = requestAnimationFrame(step)
}

function startLoop() {
  busy.value = true
  if (frameId !== null) return
  lastTime = performance.now()
  frameId = requestAnimationFrame(step)
}

// ── 끌기 ────────────────────────────────────────
function onPointerDown(event, index) {
  const anchor = event.currentTarget
  measure()

  const body = bodies[index]
  body.vx = 0
  body.vy = 0

  drag = {
    index,
    origin: { x: event.clientX, y: event.clientY },
    base: { ...positions.value[index] },
    last: { x: event.clientX, y: event.clientY, time: performance.now() },
  }
  draggingIndex.value = index
  // 마우스가 글자를 벗어나도 계속 따라오게 한다
  anchor.setPointerCapture(event.pointerId)
  startLoop()
}

function onPointerMove(event) {
  if (!drag) return
  const index = drag.index
  const word = WORDS[index]
  const body = bodies[index]
  const position = positions.value[index]

  // 벽 안쪽으로만 움직인다
  position.x = clamp(
    drag.base.x + event.clientX - drag.origin.x,
    body.halfW - word.baseX,
    BOX_W - body.halfW - word.baseX,
  )
  position.y = clamp(
    drag.base.y + event.clientY - drag.origin.y,
    body.halfH - word.baseY,
    BOX_H - body.halfH - word.baseY,
  )

  // 놓을 때 던져질 속도를 손 움직임에서 추정한다 (급격한 튐은 눌러준다)
  const now = performance.now()
  const elapsed = now - drag.last.time
  if (elapsed > 0) {
    const vx = (event.clientX - drag.last.x) / elapsed
    const vy = (event.clientY - drag.last.y) / elapsed
    body.vx = body.vx * 0.3 + vx * 0.7
    body.vy = body.vy * 0.3 + vy * 0.7
  }
  drag.last = { x: event.clientX, y: event.clientY, time: now }
}

function onPointerUp() {
  if (!drag) return
  const body = bodies[drag.index]

  if (reduceMotion) {
    // 움직임을 줄이는 설정이면 던져지지 않고 그 자리에 선다
    body.vx = 0
    body.vy = 0
  } else {
    const speed = Math.hypot(body.vx, body.vy)
    if (speed > MAX_SPEED) {
      body.vx = (body.vx / speed) * MAX_SPEED
      body.vy = (body.vy / speed) * MAX_SPEED
    }
  }

  drag = null
  draggingIndex.value = null
  startLoop()
}

function anchorStyle(word, index) {
  const position = positions.value[index]
  return {
    left: `${word.x}%`,
    top: `${word.y}%`,
    transform: `translate(calc(-50% + ${position.x}px), calc(-50% + ${position.y}px))`,
  }
}

onBeforeUnmount(() => {
  if (frameId !== null) cancelAnimationFrame(frameId)
})
</script>

<template>
  <section class="card">
    <header class="head">
      <span>말습관 상세</span>
      <span class="arrow">→</span>
    </header>

    <div class="cloud">
      <div ref="cloudRef" class="cloud-inner" :class="{ busy }">
        <span
          v-for="(word, index) in WORDS"
          :key="word.text"
          ref="anchorRefs"
          class="anchor"
          :class="{ dragging: draggingIndex === index }"
          :style="anchorStyle(word, index)"
          @pointerdown="onPointerDown($event, index)"
          @pointermove="onPointerMove"
          @pointerup="onPointerUp"
          @pointercancel="onPointerUp"
        >
          <span
            class="float"
            :class="`v${word.variant}`"
            :style="{ animationDuration: word.duration, animationDelay: word.delay }"
          >
            <span class="count">{{ word.count }}</span>
            <span
              class="text"
              :style="{
                color: word.color,
                fontSize: `${word.size}px`,
                fontWeight: word.size >= 15 ? 700 : 400,
              }"
            >
              {{ word.text }}
            </span>
          </span>
        </span>
      </div>
    </div>

    <p class="summary">“진짜”와 “근데”를 자주 써요</p>
    <p class="foot">크기와 굵기는 사용 빈도를 나타내요</p>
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

.cloud {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 170px;
  border-radius: 12px;
  background: var(--dm-surface-violet-8);
  /* 떠다니거나 끌려다니다 밖으로 삐져나오지 않게 */
  overflow: hidden;
}
.cloud-inner {
  position: relative;
  width: 300px;
  height: 170px;
}

.anchor {
  position: absolute;
  /* left / top 은 단어의 중심. transform 은 inline 으로 붙는다 (옮겨진 거리 포함) */
  cursor: grab;
  user-select: none;
  /* 손가락으로 끌 때 화면이 스크롤되지 않게 */
  touch-action: none;
}
.anchor.dragging {
  cursor: grabbing;
  /* 잡은 단어가 다른 단어 위로 올라오게 */
  z-index: 2;
}

.float {
  display: flex;
  flex-direction: column;
  align-items: center;
  animation-name: float0;
  animation-timing-function: ease-in-out;
  animation-iteration-count: infinite;
}
.float.v0 {
  animation-name: float0;
}
.float.v1 {
  animation-name: float1;
}
.float.v2 {
  animation-name: float2;
}
.float.v3 {
  animation-name: float3;
}

/*
  마우스를 올린 단어는 멈추고,
  물리 시뮬레이션이 도는 동안(busy)엔 전부 멈춘다.
  떠다니는 흔들림까지 겹치면 겹침 판정이 어긋나기 때문.
*/
.anchor:hover .float,
.cloud-inner.busy .float {
  animation-play-state: paused;
}
.anchor:hover .text {
  transform: scale(1.08);
}

.count {
  font-size: 8px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.text {
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  transition: transform 0.2s;
}

@keyframes float0 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(2px, -7px);
  }
}
@keyframes float1 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(-5px, 5px);
  }
}
@keyframes float2 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(6px, 4px);
  }
}
@keyframes float3 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(-4px, -6px);
  }
}

/* 움직임을 줄이고 싶다는 설정이면 떠다니지 않는다 (끌어서 옮기는 건 그대로 된다) */
@media (prefers-reduced-motion: reduce) {
  .float {
    animation: none;
  }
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
