// ────────────────────────────────────────────────────────────
// Pinia 스토어 = "여러 페이지가 같이 보는 공용 창고"
//
// 로그인한 사용자 정보처럼, 여러 화면에서 공통으로 필요한 데이터를
// 여기 넣어두고 아무 컴포넌트에서나 꺼내 쓴다.
//
// 이건 가장 기본적인 카운터 예시. 실제로는 user.js, auth.js 처럼
// 도메인별로 파일을 나눠서 만든다.
// ────────────────────────────────────────────────────────────

import { ref, computed } from 'vue'
import { defineStore } from 'pinia'

// 'counter' = 이 창고의 고유 이름
export const useCounterStore = defineStore('counter', () => {
  // state: 보관하는 값
  const count = ref(0)

  // getters: 값을 가공해서 보여주는 것 (읽기 전용)
  const doubleCount = computed(() => count.value * 2)

  // actions: 값을 바꾸는 함수
  function increment() {
    count.value++
  }

  // 밖에서 쓸 수 있게 내보내기
  return { count, doubleCount, increment }
})
