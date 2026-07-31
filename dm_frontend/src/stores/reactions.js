// ────────────────────────────────────────────────────────────
// 공개 대화의 좋아요 · 싫어요
//
// 목록(PublicConvoList)과 상세 모달(PublicConvoDetail)이 같이 쓴다.
// 모달에서 누르면 뒤에 있는 목록의 개수도 함께 바뀐다.
//
// 여기에는 "내가 무엇을 눌렀는지"만 담는다.
// 원래 개수는 대화 데이터(convo.likes / convo.dislikes)에 있고,
// 내가 누른 것 1 을 얹어서 보여준다. 그래서 값이 두 곳에 겹치지 않는다.
//
// 한 대화에는 좋아요와 싫어요 중 하나만 누를 수 있다.
// 같은 것을 다시 누르면 취소된다.
//
// scope 는 "누구의 프로필에서 본 대화인지"다. 대화 id 가 사람마다 1,2,3 으로
// 겹치기 때문에 scope 를 붙여 서로 섞이지 않게 한다. (예: 'friend-1', 'me')
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'

export const useReactionStore = defineStore('reactions', () => {
  // { 'friend-1:3': 'like' | 'dislike' }
  const mine = ref({})

  function keyOf(scope, id) {
    return `${scope}:${id}`
  }

  /**
   * 화면에 보여줄 개수와 내가 누른 것
   * @param {string} scope
   * @param {{ id: number|string, likes?: number, dislikes?: number }} convo
   */
  function reactionOf(scope, convo) {
    const picked = mine.value[keyOf(scope, convo.id)] ?? null
    return {
      picked,
      likes: (convo.likes ?? 0) + (picked === 'like' ? 1 : 0),
      dislikes: (convo.dislikes ?? 0) + (picked === 'dislike' ? 1 : 0),
    }
  }

  /**
   * @param {'like'|'dislike'} kind
   */
  function toggle(scope, convo, kind) {
    const key = keyOf(scope, convo.id)
    // 같은 것을 다시 누르면 취소, 다른 것을 누르면 갈아탄다
    if (mine.value[key] === kind) delete mine.value[key]
    else mine.value[key] = kind
    // TODO: 좋아요/싫어요 API 연결
  }

  return { mine, reactionOf, toggle }
})
