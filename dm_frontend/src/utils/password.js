// ────────────────────────────────────────────────────────────
// 비밀번호 규칙
//
// 회원가입(1-3)과 개인정보 수정(11-3)이 같은 규칙을 써야 하므로 여기 모았다.
// 한쪽만 고치면 "가입은 됐는데 변경은 막히는" 일이 생긴다.
//
// 규칙: 8자 이상 + 알파벳 · 숫자 · 기호를 각각 하나 이상
//   기호는 알파벳도 숫자도 공백도 아닌 글자로 본다 (!@#$ … 무엇이든 허용).
// ────────────────────────────────────────────────────────────

import { objectParticle } from '@/utils/korean'

export const PASSWORD_MIN = 8

/** 화면에 그대로 쓰는 안내 문구 (입력칸 helper · placeholder) */
export const PASSWORD_RULE_TEXT = `${PASSWORD_MIN}자 이상, 알파벳·숫자·기호를 모두 포함해야 해요.`

/**
 * 규칙별 통과 여부 — 무엇이 모자란지 화면에 하나씩 보여줄 때 쓴다.
 * @param {string} password
 */
export function passwordChecks(password) {
  const value = password ?? ''
  return {
    length: value.length >= PASSWORD_MIN,
    letter: /[a-zA-Z]/.test(value),
    number: /[0-9]/.test(value),
    // 알파벳·숫자·공백이 아닌 글자 하나
    symbol: /[^a-zA-Z0-9\s]/.test(value),
    // 공백은 규칙 위반으로 본다 (실수로 붙은 스페이스를 걸러 준다)
    noSpace: value.length > 0 && !/\s/.test(value),
  }
}

/**
 * 규칙을 어겼으면 그 이유를, 통과하면 빈 문자열을 돌려준다.
 * @param {string} password
 * @returns {string}
 */
export function passwordError(password) {
  const value = password ?? ''
  if (!value) return '비밀번호를 입력해주세요'

  const checks = passwordChecks(value)
  if (!checks.noSpace) return '비밀번호에 공백은 넣을 수 없어요'
  if (!checks.length) return `비밀번호는 ${PASSWORD_MIN}자 이상이어야 해요`

  // 모자란 것만 모아 한 번에 알려준다
  const missing = []
  if (!checks.letter) missing.push('알파벳')
  if (!checks.number) missing.push('숫자')
  if (!checks.symbol) missing.push('기호')
  if (missing.length) {
    // 조사는 마지막 낱말에 붙는다 ("알파벳을" / "숫자를")
    const words = missing.join(' · ')
    return `비밀번호에 ${words}${objectParticle(missing.at(-1))} 넣어주세요`
  }

  return ''
}

/** 규칙을 모두 지켰는지 */
export function isPasswordValid(password) {
  return passwordError(password) === ''
}
