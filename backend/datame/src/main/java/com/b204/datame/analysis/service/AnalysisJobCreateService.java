package com.b204.datame.analysis.service;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.domain.JobStatus;
import com.b204.datame.analysis.dto.req.AnalysisJobCreateRequest;
import com.b204.datame.analysis.dto.res.AnalysisJobAcceptedResponse;
import com.b204.datame.analysis.exception.AnalysisErrorCode;
import com.b204.datame.analysis.exception.AnalysisException;
import com.b204.datame.analysis.messaging.AnalysisQueueMessage;
import com.b204.datame.analysis.messaging.AnalysisQueuePublisher;
import com.b204.datame.analysis.repository.AnalysisJobRepository;
import com.b204.datame.relation.domain.RelationEntity;
import com.b204.datame.relation.repository.RelationTypeRepository;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Base64;

@Service
@RequiredArgsConstructor
public class AnalysisJobCreateService {

    // AES-GCM nonce는 96비트 고정이다.
    private static final int GCM_IV_LENGTH = 12;

    // 평문 10MB 기준. crypt_text가 MEDIUMBLOB(16MB)이라 여유가 있다.
    private static final int MAX_CIPHERTEXT_BYTES = 10 * 1024 * 1024;

    // 큐 스키마가 ownerName을 required로 요구하므로 이름과 닉네임이 모두 없을 때 쓴다.
    private static final String DEFAULT_OWNER_NAME = "사용자";

    // '전체'는 조회 전용이다. 서버가 관계별 결과를 합쳐 만든다.
    private static final String OVERALL_RELATION_TYPE = "overall";

    private final AnalysisJobRepository analysisJobRepository;
    private final RelationTypeRepository relationTypeRepository;
    private final UserRepository userRepository;
    private final AnalysisQueuePublisher analysisQueuePublisher;
    private final TransactionTemplate transactionTemplate;

    // 암호화된 채팅 원문을 저장하고 분석 큐에 등록한다.
    // 커밋이 끝난 뒤에 큐를 발행해야 워커가 아직 없는 행을 조회하지 않는다.
    public AnalysisJobAcceptedResponse create(Long userId, AnalysisJobCreateRequest request) {
        // 1단계. 암호문을 analysis_job에 저장하고 커밋한다.
        AnalysisJobEntity job = transactionTemplate.execute(status -> savePayload(userId, request));

        // 2단계. 커밋 이후에 큐에 등록한다.
        try {
            analysisQueuePublisher.publish(AnalysisQueueMessage.from(job, resolveOwnerName(userId)));
        } catch (AnalysisException e) {
            // 발행이 실패하면 처리될 수 없는 작업이므로 되돌린다.
            transactionTemplate.executeWithoutResult(status -> resetToCreated(job.getId()));
            throw e;
        }

        transactionTemplate.executeWithoutResult(status -> markQueued(job.getId()));

        return AnalysisJobAcceptedResponse.from(job);
    }

    // 소유권과 상태, 암호화 데이터를 검증한 뒤 작업에 채운다.
    private AnalysisJobEntity savePayload(Long userId, AnalysisJobCreateRequest request) {
        AnalysisJobEntity job = analysisJobRepository
                .findByIdAndUserUserId(request.getJobId(), userId)
                .orElseThrow(() -> new AnalysisException(AnalysisErrorCode.JOB_NOT_FOUND));

        if (job.getStatus() != JobStatus.CREATED) {
            throw new AnalysisException(AnalysisErrorCode.JOB_ALREADY_SUBMITTED);
        }

        RelationEntity relation = relationTypeRepository.findById(request.getRelationId())
                .orElseThrow(() -> new AnalysisException(AnalysisErrorCode.RELATION_NOT_FOUND));

        // 종합 프로필로 직접 업로드하면 집계 대상에 섞여 평균이 오염된다.
        // 프론트에서도 목록에서 빼두지만 API를 직접 호출할 수 있으므로 여기서 막는다.
        if (OVERALL_RELATION_TYPE.equals(relation.getRelationType())) {
            throw new AnalysisException(AnalysisErrorCode.OVERALL_RELATION_NOT_ALLOWED);
        }

        byte[] cryptText = decodeBase64(request.getCryptText());
        byte[] iv = decodeBase64(request.getIv());
        byte[] aesKey = decodeBase64(request.getAesKey());

        if (iv.length != GCM_IV_LENGTH) {
            throw new AnalysisException(AnalysisErrorCode.INVALID_IV_LENGTH);
        }

        if (cryptText.length > MAX_CIPHERTEXT_BYTES) {
            throw new AnalysisException(AnalysisErrorCode.PAYLOAD_TOO_LARGE);
        }

        job.uploadPayload(cryptText, iv, aesKey, request.getRelationId());
        return job;
    }

    // 큐 등록이 끝났음을 기록한다.
    private void markQueued(Long jobId) {
        analysisJobRepository.findById(jobId)
                .ifPresent(AnalysisJobEntity::markQueued);
    }

    // 큐 발행 실패로 처리될 수 없게 된 작업을 키 발급 직후 상태로 되돌린다.
    private void resetToCreated(Long jobId) {
        analysisJobRepository.findById(jobId)
                .ifPresent(AnalysisJobEntity::resetToCreated);
    }

    // 워커가 분석 대상의 화자를 구분하는 데 쓰는 이름이다.
    private String resolveOwnerName(Long userId) {
        UserEntity user = userRepository.findById(userId).orElse(null);

        if (user == null) {
            return DEFAULT_OWNER_NAME;
        }
        if (user.getName() != null && !user.getName().isBlank()) {
            return user.getName();
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        return DEFAULT_OWNER_NAME;
    }

    private byte[] decodeBase64(String value) {
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new AnalysisException(AnalysisErrorCode.INVALID_PAYLOAD_ENCODING);
        }
    }
}
