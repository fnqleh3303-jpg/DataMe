// ────────────────────────────────────────────────────────────
// 팔로우 상태 저장소
//
// 팔로우 버튼이 세 곳에 있다 (사용자 검색 · 친구 공개 프로필 · 팔로우 목록).
// 각자 상태를 들고 있으면 한 곳에서 팔로우해도 다른 곳은 모르고,
// 상자를 닫았다 열면 표시가 초기화된다. 그래서 여기 한 곳에 모았다.
//
// ⚠️ 서버 응답(UserSearchResponseDto)에 "내가 팔로우 중인지" 가 없다.
//    그래서 GET /users/me/following 으로 내 팔로잉 목록을 한 번 받아
//    userId 집합으로 들고 있다가 대조한다.
//
// 백엔드 연결
//   · GET    /users/me/following   — 처음 한 번 (ensureLoaded)
//   · POST   /users/{userId}/follow
//   · DELETE /users/{userId}/follow
//   · DELETE /users/{userId}/follow/ban  — 팔로워 삭제 (방향이 반대다)
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'
import { followUser, unfollowUser, banFollower, getFollowing } from '@/api/user'

export const useFollowStore = defineStore('follow', () => {
  // 내가 팔로우 중인 사람들의 userId
  const followingIds = ref(new Set())
  // 요청이 나가 있는 userId — 버튼을 잠가 연타를 막는다
  const pendingIds = ref(new Set())
  /*
    서버에 실제로 반영된 횟수. 팔로우/언팔로우가 성공할 때만 1 올라간다.
    목록 화면(8-1)이 이 값을 보고 다시 받아 온다.

    ⚠️ followingIds 를 보고 다시 받으면 안 된다. 그 값은 요청을 보내기 전에
       미리 바꾸므로(낙관적 갱신), 목록 조회가 팔로우 요청을 앞질러 도착해
       "예전 목록"을 받아 오고 화면이 그대로인 것처럼 보인다.
  */
  const revision = ref(0)

  let loaded = false
  let loading = null

  /** 팔로잉 목록을 처음 한 번만 받아 온다 (버튼이 보이는 화면에서 호출) */
  function ensureLoaded() {
    if (loaded) return Promise.resolve()
    loading ??= getFollowing()
      .then((list) => {
        followingIds.value = new Set(list.map((person) => person.userId))
        loaded = true
      })
      .catch(() => {
        // 못 받아오면 전부 "팔로우 안 함"으로 보인다 (누르면 서버가 판단해준다)
      })
      .finally(() => {
        loading = null
      })
    return loading
  }

  /*
    ⚠️ 화면(템플릿)에서는 이 함수를 쓰지 말고 followingIds / pendingIds 를
       직접 읽어야 한다. (예: follow.followingIds.has(id))
       함수로 감싸 부르면 Set 을 새로 갈아끼울 때 다시 그려지지 않는다.
       여기 함수들은 스크립트 안에서 값만 확인할 때 쓴다.
  */
  const isFollowing = (userId) => followingIds.value.has(userId)
  const isPending = (userId) => pendingIds.value.has(userId)

  // Set 을 갈아끼워야 화면이 다시 그려진다 (Set 은 add/delete 로 반응하지 않는다)
  function mark(userId, following) {
    const next = new Set(followingIds.value)
    if (following) next.add(userId)
    else next.delete(userId)
    followingIds.value = next
  }

  function setPending(userId, pending) {
    const next = new Set(pendingIds.value)
    if (pending) next.add(userId)
    else next.delete(userId)
    pendingIds.value = next
  }

  /**
   * 팔로우 ↔ 언팔로우 전환.
   * 화면을 먼저 바꾸고 요청을 보내며, 실패하면 되돌린다.
   * @returns {Promise<{ok: boolean, following: boolean, message?: string}>}
   */
  async function toggle(userId) {
    if (!userId || isPending(userId)) return { ok: false, following: isFollowing(userId) }

    const wasFollowing = isFollowing(userId)
    const next = !wasFollowing

    mark(userId, next)
    setPending(userId, true)

    try {
      if (next) await followUser(userId)
      else await unfollowUser(userId)
      // 서버에 반영된 뒤에만 올린다 (목록 화면이 이때 다시 받아 온다)
      revision.value += 1
      return { ok: true, following: next }
    } catch (error) {
      mark(userId, wasFollowing) // 되돌리기
      return { ok: false, following: wasFollowing, message: error?.message }
    } finally {
      setPending(userId, false)
    }
  }

  /**
   * 팔로워 삭제 — 그 사람이 나를 팔로우한 관계를 지운다.
   *
   * ⚠️ followingIds 는 건드리지 않는다. 그 값은 "내가 팔로우하는 사람"이라
   *    팔로워를 지우는 것과 아무 상관이 없다. (맞팔이던 사람을 지워도 내가
   *    그 사람을 팔로우한 것은 그대로 남는다)
   * 다만 맞팔 배지가 달라지므로 revision 을 올려 목록을 다시 받게 한다.
   *
   * @returns {Promise<{ok: boolean, message?: string}>}
   */
  async function removeFollower(userId) {
    if (!userId || isPending(userId)) return { ok: false }

    setPending(userId, true)
    try {
      await banFollower(userId)
      // 서버에 반영된 뒤에만 올린다 (목록 화면이 이때 다시 받아 온다)
      revision.value += 1
      return { ok: true }
    } catch (error) {
      return { ok: false, message: error?.message }
    } finally {
      setPending(userId, false)
    }
  }

  /** 목록 화면처럼 이미 서버 목록을 받은 곳에서 상태를 맞춰줄 때 */
  function syncFollowing(list) {
    followingIds.value = new Set(list.map((person) => person.userId))
    loaded = true
  }

  return {
    followingIds,
    pendingIds,
    revision,
    ensureLoaded,
    isFollowing,
    isPending,
    toggle,
    removeFollower,
    syncFollowing,
  }
})
