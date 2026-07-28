// ────────────────────────────────────────────────────────────
// 환경변수 모음집
//
// import.meta.env.VITE_XXX 를 컴포넌트 곳곳에서 직접 쓰지 않고,
// 여기 한 곳에서 꺼내 정리해서 내보낸다.
// → 오타 방지, 기본값 처리, "어떤 env 를 쓰는지" 한눈에 파악 가능
// ────────────────────────────────────────────────────────────

export const env = {
  // 백엔드 API 서버 주소 (.env 의 VITE_API_BASE_URL)
  // 값이 없으면 로컬 기본값으로 대체
  apiBaseUrl: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080',

  // 현재 모드 ('development' | 'production') — Vite 가 자동으로 넣어줌
  mode: import.meta.env.MODE,
  isDev: import.meta.env.DEV, // 개발 서버로 실행 중이면 true
}
