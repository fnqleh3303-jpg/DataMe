// ────────────────────────────────────────────────────────────
// 도메인별 API 함수 (예시)
//
// client.js(전화기) 를 가져다가 "어떤 주소로 무슨 요청을 하는지"를
// 기능 단위로 정리해둔다. 컴포넌트는 이 함수 이름만 부르면 됨.
//
// 실제 백엔드가 생기면 board.js, user.js 처럼 도메인별로 파일을 늘려간다.
// ────────────────────────────────────────────────────────────

import { api } from '@/api/client'

// 예) 게시글 목록 가져오기
export function fetchPosts() {
  return api.get('/posts')
}

// 예) 게시글 하나 가져오기
export function fetchPost(id) {
  return api.get(`/posts/${id}`)
}

// 예) 게시글 작성
export function createPost(data) {
  return api.post('/posts', data)
}
