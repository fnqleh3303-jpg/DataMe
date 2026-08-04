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
