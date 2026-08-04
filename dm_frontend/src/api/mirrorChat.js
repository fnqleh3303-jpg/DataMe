// ────────────────────────────────────────────────────────────
// 나와의 AI 채팅 API 모음 (백엔드 mirror-chat 컨트롤러와 1:1 대응)
//
//   · GET    /mirror-chats                 — 이전 대화 목록
//   · GET    /mirror-chats/{id}            — 대화 + 메시지 조회
//   · DELETE /mirror-chats/{id}            — 대화 삭제
//   · POST   /mirror-chats                 — 새 대화 + 최초 질문 (SSE)
//   · POST   /mirror-chats/{id}/messages   — 기존 대화에 질문 (SSE)
//
// 질문 전송 두 개는 답변이 SSE(text/event-stream)로 흘러온다:
//   accepted(새 대화 id) → token(답변 조각, 반복) → done 또는 error
// EventSource 는 POST/헤더를 못 쓰므로 fetch 스트림을 직접 읽는다.
// ────────────────────────────────────────────────────────────

import { env } from '@/config/env'
import { api, ApiError, authHeader } from './client'

/** 이전 대화 목록 — GET /mirror-chats */
export async function getChats(offset = 0, limit = 20) {
  const body = await api.get(`/mirror-chats?offset=${offset}&limit=${limit}`)
  return body.data ?? []
}

/** 대화 + 메시지 조회 — GET /mirror-chats/{id} */
export async function getChat(mirrorChatId, offset = 0, limit = 100) {
  const body = await api.get(`/mirror-chats/${mirrorChatId}?offset=${offset}&limit=${limit}`)
  return body.data
}

/** 대화 삭제 — DELETE /mirror-chats/{id} */
export function deleteChat(mirrorChatId) {
  return api.delete(`/mirror-chats/${mirrorChatId}`)
}

/*
  SSE 본문 파서 — "event: xxx\ndata: yyy\n\n" 덩어리를 이벤트로 쪼갠다.
  data 가 JSON 이면 풀어서 주고, 아니면 문자열 그대로 준다.
*/
function parseSseChunk(block) {
  let event = 'message'
  const dataLines = []
  for (const line of block.split('\n')) {
    if (line.startsWith('event:')) event = line.slice(6).trim()
    else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
  }
  const raw = dataLines.join('\n')
  let data = raw
  try {
    data = JSON.parse(raw)
  } catch {
    // JSON 이 아니면 (예: 답변 텍스트 조각) 그대로 쓴다
  }
  return { event, data }
}

/**
 * 질문 전송 + 답변 스트리밍.
 * mirrorChatId 가 없으면 새 대화(POST /mirror-chats),
 * 있으면 그 대화에 이어서(POST /mirror-chats/{id}/messages) 보낸다.
 *
 * @param {object}   options
 * @param {number}   [options.mirrorChatId]
 * @param {string}   options.question
 * @param {function} [options.onAccepted] - (data) 새 대화 식별자 이벤트
 * @param {function} [options.onToken]    - (text) 답변 조각이 올 때마다
 * @param {AbortSignal} [options.signal]  - 중단용 (화면을 떠날 때 등)
 * @returns {Promise<void>} done 이벤트가 오면 끝난다. error 면 ApiError 를 던진다.
 */
export async function streamQuestion({ mirrorChatId, question, onAccepted, onToken, signal }) {
  const path = mirrorChatId ? `/mirror-chats/${mirrorChatId}/messages` : '/mirror-chats'

  const response = await fetch(`${env.apiBaseUrl}${path}`, {
    method: 'POST',
    credentials: 'include',
    signal,
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      // 같은 질문이 두 번 저장되지 않게 요청마다 고유한 키를 붙인다
      'Idempotency-Key': crypto.randomUUID(),
      ...authHeader(),
    },
    body: JSON.stringify({ question }),
  })

  if (!response.ok || !response.body) {
    const text = await response.text().catch(() => '')
    let message = text
    try {
      message = JSON.parse(text).message || text
    } catch {
      // JSON 이 아니면 본문 그대로
    }
    throw new ApiError(response.status, message || `요청에 실패했어요 (${response.status})`)
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })

    // 이벤트 구분자(빈 줄)가 나올 때마다 앞부분을 잘라 처리한다
    let sep
    while ((sep = buffer.indexOf('\n\n')) !== -1) {
      const block = buffer.slice(0, sep)
      buffer = buffer.slice(sep + 2)
      if (!block.trim()) continue

      const { event, data } = parseSseChunk(block)
      if (event === 'accepted') onAccepted?.(data)
      else if (event === 'token') onToken?.(typeof data === 'string' ? data : (data?.token ?? ''))
      else if (event === 'done') return
      else if (event === 'error') {
        throw new ApiError(
          0,
          typeof data === 'string' ? data : (data?.message ?? 'AI 답변 생성에 실패했어요'),
        )
      }
    }
  }
}
