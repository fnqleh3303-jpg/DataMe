package com.b204.datame.analysis.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 분석 작업. 클라이언트가 암호화한 채팅 원문과 처리 상태를 보관한다.
 *
 * aes_key는 평문 AES 키가 아니라 RSA 공개키로 감싼 암호문이다.
 * 평문은 어느 컬럼에도 저장하지 않으며 복호화는 FastAPI 워커만 수행한다.
 */
@Entity
@Table(name = "analysis_job")
@Getter
@RequiredArgsConstructor
public class AnalysisJobEntity {

    // 키 발급 시점에는 소유자만 확정된다. 암호문과 관계는 제출 시점에 채운다.
    public AnalysisJobEntity(Long userId) {
        this.userId = userId;
        this.status = JobStatus.CREATED;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "job_id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    // AES-GCM 암호문. 평문 10MB 상한을 고려해 MEDIUMBLOB을 쓴다.
    @Column(name = "crypt_text", columnDefinition = "MEDIUMBLOB")
    private byte[] cryptText;

    // AES-GCM nonce 96비트 고정.
    @Column(name = "iv", columnDefinition = "BINARY(12)")
    private byte[] iv;

    // RSA-OAEP로 감싼 AES 키. RSA-4096까지 수용한다.
    @Column(name = "aes_key", length = 512)
    private byte[] aesKey;

    @Column(name = "relation_id")
    private Long relationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private JobStatus status;

    // 암호화 페이로드를 채우고 저장 완료로 전이한다. 커밋까지가 아키텍처 1단계다.
    public void uploadPayload(byte[] cryptText, byte[] iv, byte[] aesKey, Long relationId) {
        this.cryptText = cryptText;
        this.iv = iv;
        this.aesKey = aesKey;
        this.relationId = relationId;
        this.status = JobStatus.UPLOADED;
    }

    // 큐 등록이 끝났음을 기록한다. 아키텍처 2단계다.
    public void markQueued() {
        this.status = JobStatus.QUEUED;
    }

    // 큐 발행에 실패했을 때 키 발급 직후 상태로 되돌린다.
    // 같은 jobId로 재시도할 수 있게 하고, 처리되지 않을 암호문을 남기지 않는다.
    public void resetToCreated() {
        this.cryptText = null;
        this.iv = null;
        this.aesKey = null;
        this.relationId = null;
        this.status = JobStatus.CREATED;
    }
}
