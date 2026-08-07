package com.b204.datame.analysis.domain;

import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 분석 작업. 클라이언트가 암호화한 채팅 원문과 처리 상태를 보관한다.
 *
 * aes_key는 평문 AES 키가 아니라 RSA 공개키로 감싼 암호문이다.
 * 평문은 어느 컬럼에도 저장하지 않으며 복호화는 FastAPI 워커만 수행한다.
 */
@Entity
@Table(
        name = "analysis_job",
        indexes = @Index(
                name = "idx_analysis_job_cleanup",
                columnList = "status, updated_at, job_id"
        )
)
@Getter
@RequiredArgsConstructor
public class AnalysisJobEntity {

    // 키 발급 시점에는 소유자만 확정된다. 암호문과 관계는 제출 시점에 채운다.
    public AnalysisJobEntity(UserEntity user) {
        this.user = user;
        this.status = JobStatus.CREATED;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "job_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    public Long getUserId() {
        return user.getUserId();
    }

    public void setUser(UserEntity user) {
        this.user = user;
    }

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

    // 워커가 보낸 실패 코드를 해석하지 않고 그대로 보관한다.
    // enum이 아니라 VARCHAR라 값이 늘어도 ALTER TABLE이 필요 없다.
    @Column(name = "error_code", length = 30)
    private String errorCode;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 타임아웃 배치가 멈춘 작업을 찾는 기준이다.
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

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

    // 워커가 알려준 진행 상태로 전이한다. 전이 가능 여부는 서비스가 먼저 판단한다.
    public void applyProgress(JobStatus status) {
        this.status = status;
    }

    // 실패로 종료한다. errorCode는 워커가 보낸 값을 그대로 넣는다.
    // 원본은 지우지 않는다. 재시도 대상이기 때문이다.
    public void markFailed(String errorCode) {
        this.status = JobStatus.FAILED;
        this.errorCode = errorCode;
    }

    // 성공으로 종료하고 대화 원문을 지운다.
    // 분석이 끝나면 암호문은 쓸 데가 없고 원본 미보존 정책의 대상이다.
    // 전이와 삭제를 한 메서드로 묶어야 호출부에서 하나를 빼먹지 않는다.
    // relation_id는 개인정보가 아니고 통계에 필요하므로 남긴다.
    public void markCompleted() {
        this.cryptText = null;
        this.iv = null;
        this.aesKey = null;
        this.status = JobStatus.COMPLETED;
    }

    // 상태가 그대로인 콜백에도 살아 있음을 기록한다.
    // 바뀐 컬럼이 없으면 UPDATE가 나가지 않아 updated_at이 멈추고,
    // 타임아웃 배치가 정상 작업을 실패로 만든다.
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}
