// ────────────────────────────────────────────────────────────
// 토스트 = 화면 아래에 잠깐 떠서 알려주고 사라지는 쪽지
//
// 페이지를 옮기지 않고 "그 일이 접수됐다"만 알려줄 때 쓴다.
//   예) 대화 분석을 요청하면 "대화 분석이 진행중이에요" 를 띄우고
//       기다리는 화면 없이 메인에 그대로 머문다.
//
// 어디서 부르든 App.vue 에 붙어 있는 ToastHost 가 그려 준다.
// ────────────────────────────────────────────────────────────

import { ref } from 'vue'
import { defineStore } from 'pinia'

export const useToastStore = defineStore('toast', () => {
  // [{ id, message, spinner }]
  const items = ref([])
  let nextId = 1
  const timers = new Map()

  /**
   * @param {string} message  보여줄 글
   * @param {object} [options]
   * @param {boolean} [options.spinner]  왼쪽에 도는 아이콘을 붙일지
   * @param {number}  [options.duration] 몇 ms 뒤에 사라질지 (기본 3200)
   */
  function show(message, options = {}) {
    const id = nextId++
    items.value.push({ id, message, spinner: !!options.spinner })
    const timer = setTimeout(() => dismiss(id), options.duration ?? 3200)
    timers.set(id, timer)
    return id
  }

  function dismiss(id) {
    clearTimeout(timers.get(id))
    timers.delete(id)
    items.value = items.value.filter((item) => item.id !== id)
  }

  return { items, show, dismiss }
})
