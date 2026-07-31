package com.b204.datame.analysis.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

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
@Getter
@AllArgsConstructor
public enum JobStatus {

    // 키 발급으로 jobId만 확보된 상태. 암호문은 아직 없다.
    CREATED(0),

    // 암호문을 analysis_job에 저장하고 커밋한 상태. 큐 등록은 아직 안 됐다.
    UPLOADED(1),

    // 큐 등록까지 끝나 워커를 기다리는 상태.
    QUEUED(2),

    // 워커가 파일 형식과 크기를 검증하는 중.
    VALIDATING(3),

    // 워커가 복호화 후 대화를 파싱하는 중.
    PARSING(4),

    // 워커가 LLM 분석과 임베딩을 수행하는 중.
    ANALYZING(5),

    // 분석 결과가 준비되어 사용자 검토를 기다리는 상태.
    REVIEW_REQUIRED(6),

    // 결과를 프로필에 반영한 상태.
    APPLIED(7),

    // 모든 처리가 끝나고 원본이 삭제된 상태.
    COMPLETED(8),

    // 처리 실패. 재시도 대상. -1은 정상 흐름에서 이탈해 순서 비교 대상이 아니라는 뜻이다.
    FAILED(-1),

    // 사용자가 취소한 상태.
    CANCELLED(-1);

    // 정상 흐름의 진행 순서. 콜백이 앞으로 가는지 판단하는 데만 쓴다.
    private final int progressRank;

    // 더 이상 바뀌지 않는 상태. 이후에 도착하는 콜백은 무시한다.
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }

    // 진행 순서상 뒤에 있는지. 중복 콜백과 역행 콜백을 걸러낸다.
    // FAILED는 BRANCH_RANK라 항상 false다. 실패 전이는 별도로 판단한다.
    public boolean isProgressAfter(JobStatus other) {
        return this.progressRank > other.progressRank;
    }
}
