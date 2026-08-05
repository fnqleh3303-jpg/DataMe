# DataMe AI

FastAPI 기반 분석·거울자아 AI 서버

## 실행

uv sync
uv run hypercorn app.main:app --reload

## 구조

app/analysis   프로필 분석
app/mirror     거울자아
app/providers  LLM provider adapter
app/schemas    입출력 Pydantic 모델
app/core       설정·로깅·예외
app/api        라우터
tests/fixtures 검증용 fixture