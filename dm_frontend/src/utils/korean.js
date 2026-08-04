// ────────────────────────────────────────────────────────────
// 한국어 조사 붙이기
//
// 앞 글자에 받침이 있는지에 따라 조사가 달라진다.
// 화면에 뜨는 글이 이름·검색어처럼 값에 따라 바뀌면 직접 골라야 한다.
//   예) "표현 풍부도이 …" (X) → "표현 풍부도가 …" (O)
//       "없는이름 와 …"   (X) → "없는이름과 …"   (O)
//
// 한글 음절은 0xAC00 부터 종성 28개 단위로 배열돼 있어 나머지로 판별한다.
// 한글이 아닌 글자(영문·숫자)로 끝나면 받침 없는 것으로 본다.
// ────────────────────────────────────────────────────────────

/**
 * 마지막 글자에 받침이 있는지
 * @param {string} word
 */
function hasFinalConsonant(word) {
  if (!word) return false
  const code = word.charCodeAt(word.length - 1) - 0xac00
  if (code < 0 || code > 11171) return false
  return code % 28 !== 0
}

/** 이 / 가 — "공감 반응이" · "답장 속도가" */
export function subjectParticle(word) {
  return hasFinalConsonant(word) ? '이' : '가'
}

/** 와 / 과 — "준형과" · "민주와" */
export function withParticle(word) {
  return hasFinalConsonant(word) ? '과' : '와'
}

/** 을 / 를 — "알파벳을" · "숫자를" */
export function objectParticle(word) {
  return hasFinalConsonant(word) ? '을' : '를'
}
