// ────────────────────────────────────────────────────────────
// 내 프로필 API (profile-controller)
//
// 프로필은 "관계별"로 존재한다. 종합(overall)도 관계 목록의 한 종류라서
// relationId 만 바꿔 같은 엔드포인트를 부르면 된다.
//
//   GET /profiles/me                                 종합 프로필 요약
//   GET /profiles/me/relations/{id}                  관계 프로필 요약
//   GET /profiles/me/relations/{id}/spectrum         육각형 6개 축 점수
//   GET /profiles/me/relations/{id}/word-habits      말습관 (단어 사용 횟수)
//   GET /profiles/me/relations/{id}/comparison       종합 대비 관계 차이
//
// 아직 분석이 끝나지 않은 사용자는 404("프로필을 찾을 수 없습니다")가 온다.
// 에러가 아니라 "아직 없음"이므로 화면에서 안내 문구로 처리한다.
// ────────────────────────────────────────────────────────────

import { api } from '@/api/client'

// 서버 응답은 { code, message, data } 봉투에 담겨 온다
function unwrap(response) {
  return response?.data ?? null
}

// 프로필이 아직 없으면 null 로 돌려준다 (화면에서 안내 문구를 띄우도록)
async function getOrNull(path) {
  try {
    return unwrap(await api.get(path))
  } catch (error) {
    if (error?.status === 404) return null
    throw error
  }
}

export function fetchOverallProfile() {
  return getOrNull('/profiles/me')
}

export function fetchRelationProfile(relationId) {
  return getOrNull(`/profiles/me/relations/${relationId}`)
}

export function fetchSpectrum(relationId) {
  return getOrNull(`/profiles/me/relations/${relationId}/spectrum`)
}

export function fetchWordHabits(relationId) {
  return getOrNull(`/profiles/me/relations/${relationId}/word-habits`)
}

export function fetchRelationComparison(relationId) {
  return getOrNull(`/profiles/me/relations/${relationId}/comparison`)
}

/**
 * 다른 사람의 공개 프로필 — GET /users/{userId}/public-profile
 * 상대가 공개하지 않았거나 분석 전이면 null 로 돌려준다.
 * (홈의 궁합 계산과 친구 공개 프로필 화면이 쓴다)
 */
export async function fetchPublicProfile(userId) {
  try {
    return unwrap(await api.get(`/users/${userId}/public-profile`))
  } catch (error) {
    // 404 없음 / 403 비공개 — 둘 다 "볼 게 없음" 으로 본다
    if (error?.status === 404 || error?.status === 403) return null
    throw error
  }
}

/**
 * 한 관계 화면에 필요한 것을 한 번에 모아온다.
 * 하나가 404여도 나머지는 보여줄 수 있게 따로따로 받는다.
 *
 * @param {number} relationId
 * @param {boolean} withComparison  종합 탭에서는 비교할 대상이 없어 건너뛴다
 */
export async function fetchProfileBundle(relationId, { withComparison = true } = {}) {
  const [spectrum, wordHabits, comparison] = await Promise.all([
    fetchSpectrum(relationId),
    fetchWordHabits(relationId),
    withComparison ? fetchRelationComparison(relationId) : Promise.resolve(null),
  ])

  return { spectrum, wordHabits, comparison }
}
