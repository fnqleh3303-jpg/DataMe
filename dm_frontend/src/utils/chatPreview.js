// ────────────────────────────────────────────────────────────
// 올린 대화 파일 훑어보기 (브라우저에서만 계산)
//
// "분석 범위를 확인해 주세요" 카드에 쓸 값을 서버에 묻지 않고 바로 구한다.
// 파일은 어차피 암호화하려고 이미 읽으므로, 같은 텍스트를 한 번 더 훑는 것뿐이다.
//
// 카카오톡 내보내기는 기기마다 형식이 다르다. 셋 다 인식한다.
//   PC(윈도우)   2024. 8. 16. 오후 3:28, 지형선 : 호호
//   안드로이드   2024년 8월 16일 오후 3:28, 지형선 : 호호
//   모바일(대괄호) [지형선] [오후 3:28] 호호
//                  ← 날짜가 메시지 줄에 없고 구분선에만 있다
//                    --------------- 2026년 8월 4일 월요일 ---------------
//
// 어느 형식도 아니면 format 이 null 이다. 이때는 서버 분석도 실패하므로
// 업로드 전에 미리 알려줄 수 있다.
// ────────────────────────────────────────────────────────────

// 2024. 8. 16. 오후 3:28, 지형선 : 호호
const PC_MESSAGE =
  /^(\d{4})\.\s*(\d{1,2})\.\s*(\d{1,2})\.\s*(오전|오후)\s*(\d{1,2}):(\d{2}),\s*(.+?)\s*:\s*(.*)$/

// 2024년 8월 16일 오후 3:28, 지형선 : 호호
const ANDROID_MESSAGE =
  /^(\d{4})년\s*(\d{1,2})월\s*(\d{1,2})일\s*(오전|오후)\s*(\d{1,2}):(\d{2}),\s*(.+?)\s*:\s*(.*)$/

// [지형선] [오후 3:28] 호호
const BRACKET_MESSAGE = /^\[(.+?)\]\s*\[(오전|오후)\s*(\d{1,2}):(\d{2})\]\s*(.*)$/

// --------------- 2026년 8월 4일 월요일 ---------------  /  2024년 8월 16일 금요일
const DATE_LINE = /(\d{4})년\s*(\d{1,2})월\s*(\d{1,2})일/

// 발화가 아니라 첨부·삭제 표시인 것들 (분석에서 빠진다)
const MEDIA_ONLY = new Set([
  '사진',
  '동영상',
  '음성메시지',
  '이모티콘',
  '삭제된 메시지입니다.',
  '삭제된 메시지입니다',
])
const MEDIA_PREFIX = /^(?:사진 \d+장|파일:|지도:|연락처:|샵검색:|일정:|투표:)/

function isMediaOnly(content) {
  const text = content.trim()
  return MEDIA_ONLY.has(text) || MEDIA_PREFIX.test(text)
}

function toDate(year, month, day) {
  return new Date(Number(year), Number(month) - 1, Number(day))
}

/**
 * 대화 원문을 훑어 참여자·기간·메시지 수를 센다.
 *
 * @param {string} text 여러 파일이면 미리 이어붙인 전체 텍스트
 * @returns {{
 *   format: 'pc'|'android'|'bracket'|null,
 *   participants: string[],
 *   messageCount: number,
 *   excludedCount: number,
 *   firstDate: Date|null,
 *   lastDate: Date|null,
 * }}
 */
export function summarizeChat(text) {
  const senders = new Map() // 이름 → 말한 횟수 (많이 말한 순으로 보여주려고)
  let messageCount = 0
  let excludedCount = 0
  let firstDate = null
  let lastDate = null
  let format = null
  // 대괄호 형식은 날짜가 구분선에만 있어 직전 구분선 날짜를 물려준다
  let currentDate = null

  const note = (date) => {
    if (!date || Number.isNaN(date.getTime())) return
    if (!firstDate || date < firstDate) firstDate = date
    if (!lastDate || date > lastDate) lastDate = date
  }

  const add = (sender, content, date) => {
    const name = sender.trim()
    if (!name) return
    if (isMediaOnly(content)) {
      excludedCount += 1
      return
    }
    messageCount += 1
    senders.set(name, (senders.get(name) ?? 0) + 1)
    note(date)
  }

  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim()
    if (!line) continue

    // 날짜 구분선 — 대괄호 형식에서 이후 메시지의 날짜가 된다
    if (line.startsWith('---')) {
      const found = DATE_LINE.exec(line)
      if (found) currentDate = toDate(found[1], found[2], found[3])
      continue
    }

    let match = PC_MESSAGE.exec(line)
    if (match) {
      format ??= 'pc'
      add(match[7], match[8], toDate(match[1], match[2], match[3]))
      continue
    }

    match = ANDROID_MESSAGE.exec(line)
    if (match) {
      format ??= 'android'
      add(match[7], match[8], toDate(match[1], match[2], match[3]))
      continue
    }

    match = BRACKET_MESSAGE.exec(line)
    if (match) {
      format ??= 'bracket'
      add(match[1], match[5], currentDate)
      continue
    }

    // 구분선이 아닌 곳에 날짜만 있는 줄 (PC 형식의 "2024년 8월 16일 금요일")
    const dateOnly = DATE_LINE.exec(line)
    if (dateOnly && line.length < 30) currentDate = toDate(dateOnly[1], dateOnly[2], dateOnly[3])
  }

  const participants = [...senders.entries()]
    .sort((a, b) => b[1] - a[1])
    .map(([name]) => name)

  return { format, participants, messageCount, excludedCount, firstDate, lastDate }
}

// ── 화면에 넣을 문구로 ────────────────────────

function formatDate(date) {
  if (!date) return null
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}.${month}.${day}`
}

function formatParticipants(names) {
  if (!names.length) return '확인 중'
  if (names.length <= 2) return names.join(', ')
  return `${names[0]} 외 ${names.length - 1}인`
}

/**
 * summarizeChat 결과를 AnalysisScopeCard 가 쓰는 모양으로 바꾼다.
 * @param {ReturnType<typeof summarizeChat>|null} summary
 */
export function toScope(summary) {
  if (!summary || !summary.messageCount) {
    return {
      participants: '-',
      period: '-',
      messageCount: '-',
      excluded: '-',
    }
  }

  const from = formatDate(summary.firstDate)
  const to = formatDate(summary.lastDate)

  return {
    participants: formatParticipants(summary.participants),
    period: from && to ? (from === to ? from : `${from} – ${to}`) : '날짜 정보 없음',
    messageCount: `${summary.messageCount.toLocaleString()}개`,
    excluded: summary.excludedCount
      ? `사진·이모티콘 등 ${summary.excludedCount.toLocaleString()}개`
      : '없음',
  }
}
