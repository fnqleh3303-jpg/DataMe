// ────────────────────────────────────────────────────────────
// 대화 분석 API + 클라이언트 암호화
//
// 대화 원문은 서버에 평문으로 올라가면 안 된다. 브라우저에서 암호화한 뒤
// [암호문] [RSA로 감싼 AES 키] [IV] 세 조각만 보낸다.
// 백엔드는 이걸 열어볼 수 없고, RSA 개인키를 가진 AI 서버만 복호화한다.
//
// 전체 흐름
//   1) GET  /analysis-jobs/key   → 서버가 RSA 공개키와 aad(= jobId) 를 준다
//   2) 브라우저에서 AES-256 키 + IV(12byte) 생성
//   3) 대화 원문을 AES-GCM 으로 암호화 (aad 를 함께 묶는다)
//   4) AES 키를 RSA-OAEP 로 감싼다
//   5) POST /analysis-jobs       → 세 조각 + jobId + relationId 전송
//   6) GET  /analysis-jobs/{jobId} 로 진행 상태 확인 (분석은 비동기)
//
// ⚠️ AAD 는 서버가 준 aad 값을 "그대로" 쓴다. 직접 만들지 말 것.
//    AI 쪽은 str(jobId) 로 다시 만들어 대조하는데, 한 글자라도 다르면
//    복호화가 실패한다. (job:1024 같은 접두사 없음 — 확인 완료)
//
// ⚠️ WebCrypto(crypto.subtle) 는 https 와 localhost 에서만 동작한다.
//    http://192.168.x.x 처럼 열면 undefined 라 암호화가 통째로 실패한다.
// ────────────────────────────────────────────────────────────

import { api } from '@/api/client'

// ── 바이트 ↔ base64 (표준 base64. URL-safe 아님)

// btoa 는 문자열만 받는데, 큰 파일을 한 번에 넘기면 인자 개수 제한에 걸린다.
// 그래서 32KB 씩 끊어서 이어붙인다.
function toBase64(buffer) {
  const bytes = new Uint8Array(buffer)
  const CHUNK = 0x8000
  let binary = ''

  for (let i = 0; i < bytes.length; i += CHUNK) {
    binary += String.fromCharCode.apply(null, bytes.subarray(i, i + CHUNK))
  }

  return btoa(binary)
}

function fromBase64(base64) {
  const binary = atob(base64)
  const bytes = new Uint8Array(binary.length)

  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i)
  }

  return bytes
}

// ── API 호출

// 서버 응답은 { code, message, data } 봉투에 담겨 온다. 알맹이만 꺼낸다.
function unwrap(response) {
  return response?.data ?? null
}

// 관계 목록. 업로드할 때 보낼 relationId 를 여기서 얻는다.
// 응답 형태: [{ relationId, relationType }, ...]
export async function fetchRelations() {
  return unwrap(await api.get('/relation'))
}

// 암호화에 쓸 공개키와 aad 를 받아온다. 이 시점에 서버가 job 을 만들기 때문에
// aad 값이 곧 jobId 다. (응답에 jobId 필드가 따로 없다)
export async function issueAnalysisKey() {
  const data = unwrap(await api.get('/analysis-jobs/key'))

  return {
    rsaKey: data.rsaKey, // SPKI DER 을 base64 로 인코딩한 공개키
    aad: data.aad, // jobId 의 십진 문자열. 암호화에 그대로 사용
    jobId: Number(data.aad),
  }
}

// 분석 진행 상태. QUEUED / PARSING / ANALYZING / COMPLETED / FAILED 등이 온다.
export async function fetchAnalysisStatus(jobId) {
  return unwrap(await api.get(`/analysis-jobs/${jobId}`))
}

// ── 암호화

// 서버가 준 base64 공개키를 WebCrypto 가 쓸 수 있는 형태로 바꾼다.
// PEM 헤더·개행이 없는 순수 SPKI DER 이라 base64 만 풀면 된다.
async function importPublicKey(rsaKeyBase64) {
  return crypto.subtle.importKey(
    'spki',
    fromBase64(rsaKeyBase64),
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['wrapKey'],
  )
}

/**
 * 대화 원문을 암호화해 전송용 조각들로 만든다.
 * 서버로 보내지 않고 결과만 돌려주므로 테스트하기 쉽다.
 *
 * @param {string} text  대화 원문
 * @param {string} rsaKeyBase64  issueAnalysisKey() 가 준 rsaKey
 * @param {string} aad  issueAnalysisKey() 가 준 aad (그대로 사용)
 */
export async function encryptChatText(text, rsaKeyBase64, aad) {
  if (!crypto?.subtle) {
    throw new Error('이 환경에서는 암호화를 쓸 수 없습니다. https 로 접속해 주세요.')
  }

  const encoder = new TextEncoder()

  // AES 키는 RSA 로 감싸야 하므로 추출 가능(extractable = true)하게 만든다.
  const aesKey = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, true, [
    'encrypt',
  ])

  // GCM 의 IV 는 12바이트. 매 암호화마다 새로 뽑는다 (재사용하면 안전성이 깨진다).
  const iv = crypto.getRandomValues(new Uint8Array(12))

  // 인증 태그 16바이트가 암호문 뒤에 자동으로 붙는다 (WebCrypto 기본 동작).
  // AI 쪽 AESGCM.decrypt 도 뒤에 붙어 있는 형태를 기대하므로 그대로 보내면 된다.
  const cryptText = await crypto.subtle.encrypt(
    {
      name: 'AES-GCM',
      iv,
      additionalData: encoder.encode(aad),
      tagLength: 128,
    },
    aesKey,
    encoder.encode(text),
  )

  // AES 키를 RSA-OAEP(SHA-256)로 감싼다. 3072비트 키라 결과는 384바이트.
  const wrappedAesKey = await crypto.subtle.wrapKey(
    'raw',
    aesKey,
    await importPublicKey(rsaKeyBase64),
    { name: 'RSA-OAEP' },
  )

  return {
    cryptText: toBase64(cryptText),
    iv: toBase64(iv),
    aesKey: toBase64(wrappedAesKey),
  }
}

// ── 업로드 (여기만 쓰면 1~5단계가 한 번에 끝난다)

/**
 * 대화 원문을 암호화해 분석을 요청한다.
 *
 * @param {string} text  대화 원문 (여러 파일이면 미리 합쳐서 넘긴다)
 * @param {number} relationId  fetchRelations() 로 받은 관계 id
 * @returns {Promise<number>} jobId — 이 값으로 상태를 조회한다
 */
export async function requestAnalysis({ text, relationId }) {
  if (!text?.trim()) {
    throw new Error('업로드할 대화 내용이 없습니다.')
  }

  const { rsaKey, aad, jobId } = await issueAnalysisKey()
  const encrypted = await encryptChatText(text, rsaKey, aad)

  // aad 는 보내지 않는다. AI 가 jobId 로 다시 만들어 쓴다.
  await api.post('/analysis-jobs', {
    jobId,
    relationId,
    ...encrypted,
  })

  return jobId
}

// 업로드된 File 목록을 하나의 텍스트로 합친다.
// 여러 파일을 올려도 분석 작업은 하나이므로 순서대로 이어붙인다.
export async function readChatFiles(files) {
  const texts = await Promise.all(files.map((file) => file.text()))
  return texts.join('\n')
}
