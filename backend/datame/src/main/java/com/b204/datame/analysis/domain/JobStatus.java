package com.b204.datame.analysis.domain;

/**
 * 분석 작업 상태.
 *
 * CREATED → UPLOADED → QUEUED → VALIDATING → PARSING → ANALYZING
 * → REVIEW_REQUIRED → APPLIED → COMPLETED
 *                            ↘ FAILED / CANCELLED
 *
 * CREATED, UPLOADED, QUEUED, APPLIED, COMPLETED, CANCELLED는 Spring이 직접 쓴다.
 * VALIDATING, PARSING, ANALYZING, REVIEW_REQUIRED, FAILED는 FastAPI 워커가 상태 콜백으로 알려준다.
 */
public enum JobStatus {

    // 키 발급으로 jobId만 확보된 상태. 암호문은 아직 없다.
    CREATED,

    // 암호문을 analysis_job에 저장하고 커밋한 상태. 큐 등록은 아직 안 됐다.
    UPLOADED,

    // 큐 등록까지 끝나 워커를 기다리는 상태.
    QUEUED,

    // 워커가 파일 형식과 크기를 검증하는 중.
    VALIDATING,

    // 워커가 복호화 후 대화를 파싱하는 중.
    PARSING,

    // 워커가 LLM 분석과 임베딩을 수행하는 중.
    ANALYZING,

    // 분석 결과가 준비되어 사용자 검토를 기다리는 상태.
    REVIEW_REQUIRED,

    // 결과를 프로필에 반영한 상태.
    APPLIED,

    // 모든 처리가 끝나고 원본이 삭제된 상태.
    COMPLETED,

    // 처리 실패. 재시도 대상.
    FAILED,

    // 사용자가 취소한 상태.
    CANCELLED
}
