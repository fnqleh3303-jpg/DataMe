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
import { fetchRelations } from '@/api/analysis'

// 서버 응답은 { code, message, data } 봉투에 담겨 온다
function unwrap(response) {
  return response?.data ?? null
}

/*
  ── 관계 key ↔ relationId ────────────────────
  화면끼리는 ?relation=friend 같은 key 로 오가고, 서버는 relationId 를 쓴다.
  상세 화면들이 각자 관계 목록을 받지 않도록 여기서 한 번만 받아 재사용한다.
*/
export const KEY_BY_TYPE = {
  overall: 'all',
  friend: 'friend',
  romantic: 'lover',
  family: 'family',
  colleague: 'coworker',
  other: 'etc',
}

export const RELATION_LABELS = {
  all: '종합',
  friend: '친구',
  lover: '연인',
  family: '가족',
  coworker: '동료',
  etc: '기타',
}

let relationCache = null

/** 관계 key('friend')로 서버 relationId 를 얻는다. 못 찾으면 null. */
export async function resolveRelationId(key = 'all') {
  relationCache ??= await fetchRelations()
  const found = (relationCache ?? []).find((item) => KEY_BY_TYPE[item.relationType] === key)
  return found?.relationId ?? null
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

/*
  ── 이전 기록 ────────────────────────────────
  프로필은 분석할 때마다 갱신되고, 그 시점들이 기록으로 쌓인다.
  목록의 snapshotProfileId 가 "그때로 되돌려 보는" 기준점이다.
*/

/**
 * 이전 기록 목록 — GET /profiles/me/history
 * @returns {Promise<{items: Array<{snapshotProfileId, snapshotAt, updatedRelationId, relationType, conversationType}>, page, size, hasNext}|null>}
 */
export function fetchProfileHistory({ page = 0, size = 20 } = {}) {
  return getOrNull(`/profiles/me/history?page=${page}&size=${size}`)
}

/**
 * 그 시점의 관계 프로필 — GET /profiles/me/history/{snapshotProfileId}/relations/{relationId}
 * profile · spectrum · wordHabits · comparison 을 한 번에 준다.
 * (종합을 조회하면 comparison 은 null)
 */
export function fetchProfileHistoryDetail(snapshotProfileId, relationId) {
  return getOrNull(`/profiles/me/history/${snapshotProfileId}/relations/${relationId}`)
}

/**
 * 지금 프로필 또는 과거 시점 프로필을 같은 모양으로 받아온다.
 * snapshotProfileId 가 있으면 그때의 기록을, 없으면 현재 값을 준다.
 * 두 응답이 같은 구조(spectrum/wordHabits/comparison)라 화면은 구분할 필요가 없다.
 */
export async function fetchProfileBundleAt(
  relationId,
  { snapshotProfileId = null, withComparison = true } = {},
) {
  if (!snapshotProfileId) {
    const bundle = await fetchProfileBundle(relationId, { withComparison })
    return { ...bundle, snapshotAt: null }
  }

  const detail = await fetchProfileHistoryDetail(snapshotProfileId, relationId)
  return {
    spectrum: detail?.spectrum ?? null,
    wordHabits: detail?.wordHabits ?? null,
    comparison: detail?.comparison ?? null,
    snapshotAt: detail?.snapshotAt ?? null,
  }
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
