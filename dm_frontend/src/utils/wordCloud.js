// ────────────────────────────────────────────────────────────
// 단어 구름 배치 틀
//
// 단어 위치·글자 크기는 시안이 정해둔 자리(7칸)를 그대로 쓰고,
// 어떤 단어가 몇 번 쓰였는지만 갈아끼운다. 많이 쓴 단어부터 큰 자리에 들어간다.
//
// 서버(word-habits)의 wordCount 는 [{ word, count }] 형태라
// toCloudWords(list) 로 바로 넘길 수 있다.
// ────────────────────────────────────────────────────────────

// 시안 231:1090 — x/y 는 구름 상자 기준 중심 위치(%)
const SLOTS = [
  { size: 30, x: 61.9, y: 22.8, bold: true },
  { size: 24, x: 23.9, y: 49.3, bold: true },
  { size: 18, x: 80, y: 57.8, bold: true },
  { size: 16, x: 19.9, y: 18.2, bold: true },
  { size: 15, x: 55, y: 81.5, bold: true },
  { size: 12, x: 9.9, y: 82.3, bold: false },
  { size: 11, x: 85, y: 17.4, bold: false },
]

/**
 * 단어 목록을 배치 틀에 채워 넣는다. 칸(7개)보다 많으면 잘라낸다.
 *
 * @param {Array<{word: string, count: number}|[string, number]>} words
 * @returns {Array<{text, count, size, x, y, bold}>}
 */
export function toCloudWords(words = []) {
  return SLOTS.map((slot, index) => {
    const item = words[index]
    if (!item) return null

    const [text, count] = Array.isArray(item) ? item : [item.word, item.count]
    return { ...slot, text, count }
  }).filter(Boolean)
}

// ────────────────────────────────────────────────────────────
// 개수를 골라서 보는 구름 (30 / 20 / 10)
//
// 시안 배치 틀은 칸 수가 고정(7·12·16칸)이라 "30개 보기"를 담을 수 없다.
// 그래서 상자 크기와 단어 개수를 받아 자리를 직접 만든다.
//   · 상자를 격자로 나누고, 많이 쓴 단어부터 가운데 칸에 앉힌다
//   · 글자 크기는 사용 횟수에 비례하되 한 칸에 들어갈 만큼으로 잡는다
//   · 격자 티가 나지 않게 칸 안에서 조금씩 흔들어 놓는다
//     (무작위가 아니라 순서로 정해서 같은 목록이면 항상 같은 그림)
// ────────────────────────────────────────────────────────────

/** 화면에서 고를 수 있는 단어 수 */
export const WORD_LIMITS = [30, 20, 10]
export const DEFAULT_WORD_LIMIT = 30

const MAX_FONT = 52
const MIN_FONT = 10

function clamp(value, min, max) {
  if (min > max) return (min + max) / 2
  return Math.min(Math.max(value, min), max)
}

/** 서버 형태([{word,count}])·튜플·이미 정리된 형태를 모두 {text,count} 로 맞춘다 */
function normalize(words) {
  return words
    .map((item) => {
      if (Array.isArray(item)) return { text: item[0], count: item[1] ?? 0 }
      return { text: item.text ?? item.word, count: item.count ?? 0 }
    })
    .filter((item) => item.text)
    .sort((a, b) => b.count - a.count)
}

/**
 * 단어 목록을 상자 크기에 맞춰 배치한다.
 *
 * @param {Array} words [{word,count}] · [{text,count}] · [[text,count]]
 * @param {{width:number, height:number, limit:number}} options 상자 크기(px)와 보여줄 개수
 * @returns {Array<{text, count, size, x, y, bold}>} x/y 는 상자 기준 중심 위치(%)
 */
export function layoutWords(words = [], { width = 300, height = 170, limit } = {}) {
  const list = normalize(words).slice(0, limit ?? words.length)
  const count = list.length
  if (!count) return []

  const boxW = Math.max(120, width || 300)
  const boxH = Math.max(80, height || 170)

  // 넓은 상자는 칸을 옆으로 더 많이 잡는다 (가로세로 비율 그대로)
  const cols = clamp(Math.round(Math.sqrt(count * (boxW / boxH))), 1, count)
  const rows = Math.ceil(count / cols)
  const cellW = boxW / cols
  const cellH = boxH / rows

  // 한 칸에 들어갈 수 있는 글자 크기 (한글 두세 글자 + 위에 붙는 횟수 글자)
  const maxSize = clamp(Math.min(cellW / 2.8, cellH * 0.58), MIN_FONT + 2, MAX_FONT)
  const minSize = clamp(maxSize * 0.42, MIN_FONT, maxSize - 1)

  const top = list[0].count
  const bottom = list[count - 1].count
  const span = top - bottom

  // 줄마다 몇 개씩 놓을지 — 남는 개수를 위쪽 줄부터 하나씩 나눈다
  const perRow = Array.from(
    { length: rows },
    (_, row) => Math.floor(count / rows) + (row < count % rows ? 1 : 0),
  )

  // 칸을 만들고 가운데에서 가까운 순서로 줄 세운다 → 많이 쓴 단어가 가운데로 간다
  const cells = []
  perRow.forEach((inRow, row) => {
    for (let col = 0; col < inRow; col += 1) {
      const x = ((col + 0.5) / inRow) * 100
      const y = ((row + 0.5) / rows) * 100
      cells.push({
        x,
        y,
        row,
        col,
        // % 가 아니라 px 거리로 재야 납작한 상자에서도 가운데가 제대로 잡힌다
        dist: Math.hypot(((x - 50) / 100) * boxW, ((y - 50) / 100) * boxH),
      })
    }
  })
  cells.sort((a, b) => a.dist - b.dist || a.row - b.row || a.col - b.col)

  return list.map((item, rank) => {
    const cell = cells[rank]
    // 횟수 차이를 크기로 (전부 같은 횟수면 순위로)
    const ratio = span > 0 ? (item.count - bottom) / span : 1 - rank / Math.max(1, count - 1)
    const size = Math.round(minSize + (maxSize - minSize) * ratio ** 0.6)

    const shakeX = ((((rank * 37) % 9) / 9 - 0.5) * cellW * 0.3) / boxW
    const shakeY = ((((rank * 53) % 7) / 7 - 0.5) * cellH * 0.28) / boxH

    // 벽에 글자가 잘리지 않게 반 글자만큼 떼어 놓는다
    const halfW = ((item.text.length * size * 0.56) / 2 / boxW) * 100
    const halfH = ((size * 0.9) / boxH) * 100

    return {
      text: item.text,
      count: item.count,
      size,
      x: clamp(cell.x + shakeX * 100, halfW, 100 - halfW),
      y: clamp(cell.y + shakeY * 100, halfH, 100 - halfH),
      bold: size >= (maxSize + minSize) / 2,
    }
  })
}
