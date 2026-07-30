// ────────────────────────────────────────────────────────────
// 한 페이지 안에서 특정 구역으로 부드럽게 스크롤하는 도우미
//
// 메인 화면의 "내 프로필 만들기"(히어로 버튼 · 랜딩 헤더 버튼)가
// 아래 대화 분석 구역으로 내려가는 데 쓴다.
// 버튼이 있는 곳(레이아웃)과 구역이 있는 곳(뷰)이 달라서 여기 빼뒀다.
// ────────────────────────────────────────────────────────────

/**
 * id 를 가진 요소로 스크롤한다.
 * 움직임을 줄이는 설정이면 애니메이션 없이 바로 이동한다.
 * @param {string} id - 예: 'analyze'
 * @returns {boolean} 그 요소를 찾아 이동했는지
 */
export function scrollToId(id) {
  const target = document.getElementById(id)
  if (!target) return false

  const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  target.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' })
  return true
}
