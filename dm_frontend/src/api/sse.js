// ────────────────────────────────────────────────────────────
// SSE(서버가 답변을 조각조각 흘려보내는 방식) 읽기 도구
//
// 나와의 AI 채팅(mirror-chats)과 친구 AI 대화(persona-chats)가
// 똑같은 형식으로 답변을 보내서 공통으로 뽑아 뒀다.
//   accepted(식별자) → token(답변 조각, 반복) → done 또는 error
//
// EventSource 는 POST·헤더를 못 쓰므로 fetch 스트림을 직접 읽는다.
// ────────────────────────────────────────────────────────────

import { env } from '@/config/env'
import { ApiError, authHeader } from './client'

/*
  "event: xxx\ndata: yyy\n\n" 한 덩어리를 이벤트로 쪼갠다.
  data 가 JSON 이면 풀어서 주고, 아니면 문자열 그대로 준다.
*/
function parseSseBlock(block) {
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

/*
  token 이벤트에서 글자 조각을 꺼낸다.

  ⚠️ 백엔드는 조각을 delta 에 담아 보낸다.
     (MirrorStreamEvent.token(delta, …) · PersonaSseEventPayload.token(delta, …))
     예전에 token 이라는 이름으로 읽고 있었는데 그런 필드가 없어서 항상 빈
     문자열이 됐고, 그래서 AI 답변 말풍선이 아예 그려지지 않았다.
  문자열로 그냥 오는 경우도 있어 둘 다 받는다.
*/
function readDelta(data) {
  if (typeof data === 'string') return data
  return data?.delta ?? data?.token ?? ''
}

/**
 * 질문을 POST 로 보내고 답변 스트림을 끝까지 읽는다.
 *
 * @param {string}   path                 - 예: '/persona-chats/12/messages'
 * @param {object}   body                 - 요청 본문 (예: { question })
 * @param {object}   handlers
 * @param {function} [handlers.onAccepted] - (data) 접수 이벤트 (대화·메시지 식별자)
 * @param {function} [handlers.onToken]    - (text) 답변 조각이 올 때마다
 * @param {function} [handlers.onDone]     - ({content, messageId}) 답변 전문과 저장된 id
 * @param {AbortSignal} [handlers.signal]  - 중단용 (화면을 떠날 때 등)
 * @returns {Promise<void>} done 이벤트가 오면 끝난다. error 면 ApiError 를 던진다.
 */
export async function streamSse(path, body, { onAccepted, onToken, onDone, signal } = {}) {
  const response = await fetch(`${env.apiBaseUrl}${path}`, {
    method: 'POST',
    credentials: 'include',
    signal,
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream, application/json',
      // 같은 질문이 두 번 저장되지 않게 요청마다 고유한 키를 붙인다
      'Idempotency-Key': crypto.randomUUID(),
      ...authHeader(),
    },
    body: JSON.stringify(body),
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

      const { event, data } = parseSseBlock(block)
      if (event === 'accepted') onAccepted?.(data)
      else if (event === 'token') onToken?.(readDelta(data))
      else if (event === 'done') {
        /*
          done 은 답변 전문(content)과 저장된 messageId 를 함께 준다.
          조각을 하나라도 놓쳤거나(중간 끊김) 조각이 통째로 안 왔을 때도
          이걸로 화면을 맞출 수 있어서 그대로 넘겨준다.
        */
        onDone?.({
          content: typeof data === 'string' ? data : (data?.content ?? ''),
          messageId: typeof data === 'object' ? (data?.messageId ?? null) : null,
        })
        return
      } else if (event === 'error') {
        throw new ApiError(
          0,
          typeof data === 'string' ? data : (data?.errorMessage ?? 'AI 답변 생성에 실패했어요'),
        )
      }
    }
  }
}
