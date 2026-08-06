<!--
  WordCloudField = 떠다니고 잡아서 던질 수 있는 단어 구름

  말습관 카드(4-3 / 5-1)와 말습관 상세 화면(5-4)이 함께 쓴다.
  카드 껍데기(제목·요약)는 쓰는 쪽이 담당하고, 여기서는 구름만 그린다.

  단어는 이렇게 움직인다.
    1. 가만히 두면 제자리에서 천천히 떠다닌다 (CSS 애니메이션)
    2. 마우스를 올리면 그 단어만 멈춘다
    3. 잡아서 끌 수 있고, 세게 던지면 관성으로 날아가 벽에 튕긴다
    4. 날아가다 다른 단어를 만나면 밀어낸다 (큰 글자가 작은 글자를 더 세게 민다)
    5. 페이지를 스크롤하면 단어들이 한꺼번에 던져진 것처럼 날아간다

  스크롤 쏠림은 제자리에서 흔들리는 게 아니라, 단어를 하나씩 잡아 한꺼번에
  던진 것처럼 동작한다. 그래서 던지기와 같은 속도(vx · vy)를 그대로 쓴다.
    · 아래로 스크롤 → 위로 던져져 천장에 튕기고 반대쪽으로 날아간다
    · 위로 스크롤   → 아래로 던져져 바닥에 튕기고 반대쪽으로 날아간다
  단어마다 세기가 조금씩 다르고 좌우로도 흩어져서 한 덩어리로 움직이지 않는다.
  (작은 글자가 더 가벼워 멀리 간다)

  x / y 는 구름 상자를 기준으로 한 % 라서 상자 크기가 바뀌어도 배치가 유지된다.

  자리(x/y/size)가 없는 목록([{text,count}])을 주면 여기서 직접 배치한다.
  개수를 골라 보는 화면(30/20/10개)은 칸 수가 정해진 시안 틀을 쓸 수 없어서,
  실제로 그려진 상자 크기를 재서 layoutWords 로 자리를 만든다.
-->
<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { layoutWords } from '@/utils/wordCloud'

const props = defineProps({
  // [{ text, count, size, x, y, bold }] — x/y 는 단어 중심 위치(%), size 는 글자 크기(px)
  // 자리 없이 [{ text, count }] 만 줘도 된다 (상자 크기에 맞춰 알아서 배치)
  words: {
    type: Array,
    required: true,
  },
  // 구름 상자 크기(px). width 가 null 이면 부모 폭을 채운다
  width: { type: Number, default: 300 },
  height: { type: Number, default: 170 },
  /*
    true 면 사용 횟수 순서대로 빨·주·노·초·파·남·보 7색을 입힌다.
    false 면 모두 대표색 하나로 (시안 5-4 의 모습)
  */
  rainbow: { type: Boolean, default: true },
  // 단어 위 사용횟수 글자 크기 (카드는 8px, 상세 화면은 9px)
  countSize: { type: Number, default: 8 },
  // 구름 상자에 연한 보라 배경을 깔지 (상세 화면은 배경 없음)
  tinted: { type: Boolean, default: true },
})

const RAINBOW_STEPS = 7
// 떠다니는 궤적 4종을 돌려 쓴다 (전부 같은 방향으로 움직이면 어색하다)
const FLOAT_VARIANTS = 4

/*
  실제로 그려진 상자 크기. 자리를 직접 만들 때만 쓴다.
  처음에는 prop 값으로 시작하고, 그려진 뒤 재서 갈아끼운다.
  (폭이 null 이면 부모를 채우므로 재보기 전에는 알 수 없다)
*/
const measured = ref({ w: props.width ?? 300, h: props.height })
// 폭이 조금 흔들릴 때마다 다시 배치하면 어지러워서 이만큼 바뀔 때만 다시 잡는다
const RELAYOUT_STEP = 8

// 자리가 없는 목록이면 상자 크기에 맞춰 직접 배치한다
const PLACED = computed(() => {
  if (!props.words.length) return []
  if (props.words[0]?.x !== undefined) return props.words

  return layoutWords(props.words, { width: measured.value.w, height: measured.value.h })
})

// 사용량 내림차순으로 정렬한다. 이 순서가 아래 모든 배열의 기준이 된다.
const WORDS = computed(() => {
  const sorted = [...PLACED.value].sort((a, b) => b.count - a.count)

  return sorted.map((word, index) => ({
    ...word,
    /*
      순위를 7색에 고르게 나눠 담는다.
        · 7개  → 한 색에 1개씩
        · 14개 → 한 색에 2개씩
      개수가 몇이든 빨 → 보 를 전부 쓰고 순서도 유지된다.
    */
    color: props.rainbow
      ? `var(--dm-rainbow-${Math.floor((index * RAINBOW_STEPS) / sorted.length) + 1})`
      : 'var(--dm-brand-purple)',
    variant: index % FLOAT_VARIANTS,
    // 단어마다 속도·시작 시점을 조금씩 다르게 (무작위 대신 순서로 정해 항상 같게)
    duration: `${5.5 + (index % 3) * 0.9}s`,
    delay: `${index * -0.7}s`,
  }))
})

// ── 물리 ────────────────────────────────────────
// 속도 단위는 px/ms
const FRICTION = 0.94 // 16.67ms 마다 남는 속도 비율
const WALL_BOUNCE = 0.78 // 벽에 튕길 때 남는 속도 (튕긴 뒤 반대쪽으로 시원하게 날아가도록)
const WORD_BOUNCE = 0.6 // 단어끼리 부딪힐 때 남는 속도
const MAX_SPEED = 2.5 // 너무 빨라지지 않게
const SLEEP_SPEED = 0.01 // 이보다 느려지면 멈춘 것으로 본다

// 스크롤 출렁임 — 용수철처럼 0 으로 돌아온다
/*
  스크롤로 던지는 세기.
  단어마다 다르게 던져야 "각자 던져진" 느낌이 나므로 index 로 편차를 만든다.
  (무작위 대신 순서로 정해 같은 스크롤에 항상 같게 움직인다)
*/
const SCROLL_THROW = 0.005 // 스크롤 1px 당 얻는 세로 속도 (px/ms)
const SCROLL_STEP_MAX = 90 // 한 번의 스크롤에서 인정하는 최대 거리(px)
const SCROLL_SPREAD = 0.4 // 세로 속도 대비 좌우로 흩어지는 정도

// 화면에 그려지는 위치 (원래 자리에서 얼마나 옮겨졌는지, px)
const positions = ref([])
// 시뮬레이션 값 — 매 프레임 바뀌므로 반응형으로 두지 않는다
let bodies = []
// 구름 상자 크기 (잡을 때마다 실제 값을 다시 잰다)
let boxW = props.width ?? 300
let boxH = props.height

// 단어 목록이 바뀌면(관계 전환·개수 변경 등) 위치·속도를 처음 상태로 되돌린다
watch(
  WORDS,
  async (list) => {
    positions.value = list.map(() => ({ x: 0, y: 0 }))
    bodies = list.map((word) => ({
      vx: 0,
      vy: 0,
      halfW: 20,
      halfH: 14,
      // 글자가 클수록 무거워서 작은 글자를 더 잘 밀어낸다
      mass: word.size,
    }))

    // 새 글자가 그려진 뒤에 크기를 재서 겹친 것만 떼어놓는다
    await nextTick()
    settle()
  },
  { immediate: true },
)

// 단어의 원래 자리 (상자 기준 px) — 상자 크기가 바뀌면 함께 따라간다
function baseOf(index) {
  const word = WORDS.value[index]
  return { x: (word.x / 100) * boxW, y: (word.y / 100) * boxH }
}

const cloudRef = ref(null)
const anchorRefs = ref([])
// 시뮬레이션이 도는 동안엔 떠다니기를 멈춘다 (겹침 판정이 어긋나지 않게)
const busy = ref(false)
const draggingIndex = ref(null)

let frameId = null
let lastTime = 0
let drag = null
const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

// 상자 크기와 단어 크기를 실제 렌더 결과에서 재둔다 (겹침·벽 판정에 쓴다)
function measure() {
  const box = cloudRef.value?.getBoundingClientRect()
  if (box) {
    boxW = box.width
    boxH = box.height

    // 자리를 직접 만드는 경우, 상자가 눈에 띄게 달라졌으면 다시 배치한다
    if (
      Math.abs(measured.value.w - box.width) >= RELAYOUT_STEP ||
      Math.abs(measured.value.h - box.height) >= RELAYOUT_STEP
    ) {
      measured.value = { w: box.width, h: box.height }
    }
  }
  anchorRefs.value.forEach((element, index) => {
    if (!element || !bodies[index]) return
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
  const base = baseOf(index)
  const body = bodies[index]
  const position = positions.value[index]

  const minX = body.halfW - base.x
  const maxX = boxW - body.halfW - base.x
  const minY = body.halfH - base.y
  const maxY = boxH - body.halfH - base.y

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

  const baseA = baseOf(a)
  const baseB = baseOf(b)
  const dx = baseB.x + posB.x - (baseA.x + posA.x)
  const dy = baseB.y + posB.y - (baseA.y + posA.y)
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
  const key = axis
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
  const count = WORDS.value.length

  for (let index = 0; index < count; index += 1) {
    if (draggingIndex.value === index) continue
    const body = bodies[index]
    const position = positions.value[index]

    body.vx *= decay
    body.vy *= decay
    position.x += body.vx * dt
    position.y += body.vy * dt
    collideWall(index)
  }

  for (let a = 0; a < count; a += 1) {
    for (let b = a + 1; b < count; b += 1) {
      collidePair(a, b)
    }
  }

  // 밀려나면서 벽을 넘어갈 수 있으니 벽 보정을 한 번 더 (벽이 항상 마지막 판정)
  for (let index = 0; index < count; index += 1) {
    if (draggingIndex.value === index) continue
    collideWall(index)
  }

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

/*
  겹친 글자 떼어놓기 — 처음 그려질 때와 목록이 바뀔 때 한 번씩 돈다.
  자리를 격자로 잡아도 글자 길이가 저마다 달라서 옆 칸과 살짝 겹칠 수 있다.
  움직임 없이 위치만 밀어내므로(속도는 전부 0) 화면이 흔들리지 않는다.
  한 번에 다 안 떨어지는 경우(줄줄이 겹친 경우)가 있어 몇 번 반복한다.
*/
function settle(passes = 6) {
  if (!cloudRef.value) return
  measure()

  const count = WORDS.value.length
  for (let pass = 0; pass < passes; pass += 1) {
    for (let a = 0; a < count; a += 1) {
      for (let b = a + 1; b < count; b += 1) collidePair(a, b)
    }
    for (let index = 0; index < count; index += 1) collideWall(index)
  }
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
  const base = baseOf(index)
  const body = bodies[index]
  const position = positions.value[index]

  // 벽 안쪽으로만 움직인다
  position.x = clamp(
    drag.base.x + event.clientX - drag.origin.x,
    body.halfW - base.x,
    boxW - body.halfW - base.x,
  )
  position.y = clamp(
    drag.base.y + event.clientY - drag.origin.y,
    body.halfH - base.y,
    boxH - body.halfH - base.y,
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

// ── 스크롤로 던지기 ──────────────────────────────
let lastScrollY = 0

/*
  스크롤 방향과 반대쪽으로 단어를 한꺼번에 던진다.
    · 아래로 스크롤(delta > 0) → 위로 (vy 음수) → 천장에 튕기고 반대쪽으로
    · 위로 스크롤(delta < 0)   → 아래로 (vy 양수) → 바닥에 튕기고 반대쪽으로
  세기는 단어마다 다르고 좌우로도 흩어져서 각자 던져진 것처럼 보인다.
  (예전에는 던진 뒤 잠깐 중력을 걸어 벽에 붙였는데, 튕겼으면 날아가는 게
   자연스러워서 뺐다)
*/
function onScroll() {
  if (reduceMotion) return

  const current = window.scrollY
  const delta = current - lastScrollY
  lastScrollY = current
  if (!delta) return

  // 화면에 보이지 않는 구름은 움직일 필요가 없다
  const box = cloudRef.value?.getBoundingClientRect()
  if (!box || box.bottom < 0 || box.top > window.innerHeight) return

  measure()

  // 아래로 스크롤하면 위로 던진다
  const direction = delta > 0 ? -1 : 1
  const power = Math.min(Math.abs(delta), SCROLL_STEP_MAX) * SCROLL_THROW

  bodies.forEach((body, index) => {
    // 작은 글자가 더 가벼워 멀리 간다 (mass 는 글자 크기 px)
    const light = 24 / Math.max(10, body.mass)
    // 단어마다 0.65 ~ 1.35 배로 다르게 (순서로 정해 항상 같게)
    const vary = 0.65 + (((index * 37) % 71) / 71) * 0.7
    const throwSpeed = power * light * vary

    body.vy += direction * throwSpeed
    /*
      좌우 흩어짐. 예전에는 단어마다 방향이 고정(짝수=오른쪽, 홀수=왼쪽)이라
      스크롤할 때마다 같은 쪽으로 쌓여 결국 좌우 벽에 박혔다.
      이제 제자리에서 밀려나 있으면 돌아오는 쪽으로 흩어져서
      아무리 흔들어도 구름이 가운데로 다시 모인다.
    */
    const offsetX = positions.value[index].x
    const sideSign = Math.abs(offsetX) > 8 ? -Math.sign(offsetX) : index % 2 === 0 ? 1 : -1
    body.vx += sideSign * throwSpeed * SCROLL_SPREAD

    const speed = Math.hypot(body.vx, body.vy)
    if (speed > MAX_SPEED) {
      body.vx = (body.vx / speed) * MAX_SPEED
      body.vy = (body.vy / speed) * MAX_SPEED
    }
  })
  startLoop()
}

/*
  상자 크기 지켜보기 — 자리를 직접 만들 때 필요하다.
  관계 탭을 바꾸면 카드 폭이 0.45초 동안 자라거나 줄어들기 때문에
  창 크기 변화만으로는 알 수 없어서 ResizeObserver 로 본다.
*/
let sizeWatcher = null

onMounted(() => {
  lastScrollY = window.scrollY
  window.addEventListener('scroll', onScroll, { passive: true })

  settle()
  if (cloudRef.value && typeof ResizeObserver !== 'undefined') {
    /*
      상자 크기가 바뀌면 다시 재고(자리를 직접 만드는 경우 새로 배치된다),
      바뀐 폭에서 겹친 글자를 떼어놓는다.
    */
    sizeWatcher = new ResizeObserver(() => {
      measure()
      settle(2)
    })
    sizeWatcher.observe(cloudRef.value)
  }
})

function anchorStyle(word, index) {
  const position = positions.value[index]
  return {
    left: `${word.x}%`,
    top: `${word.y}%`,
    transform: `translate(calc(-50% + ${position.x}px), calc(-50% + ${position.y}px))`,
  }
}

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  sizeWatcher?.disconnect()
  if (frameId !== null) cancelAnimationFrame(frameId)
})
</script>

<template>
  <div class="cloud" :class="{ tinted }" :style="{ height: `${height}px` }">
    <div
      ref="cloudRef"
      class="cloud-inner"
      :class="{ busy, holding: draggingIndex !== null }"
      :style="{ width: width ? `${width}px` : '100%', height: `${height}px` }"
    >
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
          <span class="count" :style="{ fontSize: `${countSize}px` }">{{ word.count }}</span>
          <span
            class="text"
            :style="{
              color: word.color,
              fontSize: `${word.size}px`,
              fontWeight: word.bold ? 700 : 400,
            }"
          >
            {{ word.text }}
          </span>
        </span>
      </span>
    </div>
  </div>
</template>

<style scoped>
.cloud {
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  /* 떠다니거나 끌려다니다 밖으로 삐져나오지 않게 */
  overflow: hidden;
  /* 크기가 바뀔 때 부드럽게 */
  transition: height 0.45s cubic-bezier(0.4, 0, 0.2, 1);
}
.cloud.tinted {
  background: var(--dm-surface-violet-8);
}
/* 폭·높이는 inline 으로 들어온다 */
.cloud-inner {
  position: relative;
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
/*
  잡고 있는 동안에는 상자 어디에 있어도 쥔 손 모양을 유지한다.
  (빠르게 끌면 마우스가 글자를 벗어나 커서가 되돌아가 버린다)
*/
.cloud-inner.holding,
.cloud-inner.holding .anchor {
  cursor: grabbing;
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
/* 쥐고 있는 동안엔 살짝 더 커진다 (그림자는 넣지 않는다) */
.anchor.dragging .text {
  transform: scale(1.16);
}

/* 크기는 countSize prop 으로 들어온다 */
.count {
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.text {
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  transition: transform 0.2s;
}

/* 가만히 있을 때 떠다니는 폭 — 예전보다 조금씩 키웠다 (생동감) */
@keyframes float0 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(3px, -10px);
  }
}
@keyframes float1 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(-7px, 7px);
  }
}
@keyframes float2 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(8px, 6px);
  }
}
@keyframes float3 {
  0%,
  100% {
    transform: translate(0, 0);
  }
  50% {
    transform: translate(-6px, -9px);
  }
}

/* 움직임을 줄이고 싶다는 설정이면 떠다니지 않는다 (끌어서 옮기는 건 그대로 된다) */
@media (prefers-reduced-motion: reduce) {
  .float {
    animation: none;
  }
}
</style>
