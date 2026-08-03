package com.b204.datame.analysis.service;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.domain.JobStatus;
import com.b204.datame.analysis.dto.res.AnalysisJobKeyResponse;
import com.b204.datame.analysis.repository.AnalysisJobRepository;
import com.b204.datame.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.PublicKey;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class AnalysisJobKeyService {

    private final AnalysisJobRepository analysisJobRepository;
    private final UserRepository userRepository;

    // RsaPublicKeyConfig가 등록한 빈을 재사용한다. 개인키는 FastAPI에만 있다.
    private final PublicKey dataEncryptionPublicKey;

    // 암호화에 필요한 RSA 공개키와 jobId를 발급한다.
    // 발급만 받고 제출하지 않은 작업이 있으면 재사용해 빈 행이 쌓이지 않게 한다.
    @Transactional
    public AnalysisJobKeyResponse issueKey(Long userId) {
        AnalysisJobEntity job = analysisJobRepository
                .findFirstByUserUserIdAndStatusOrderByIdDesc(userId, JobStatus.CREATED)
                .orElseGet(() -> analysisJobRepository.save(
                        new AnalysisJobEntity(userRepository.getReferenceById(userId))
                ));

        return AnalysisJobKeyResponse.from(job, encodePublicKey());
    }

    // PublicKey.getEncoded()는 SPKI DER을 반환한다.
    // 브라우저의 crypto.subtle.importKey('spki', ...)가 그대로 받는 형식이다.
    private String encodePublicKey() {
        return Base64.getEncoder().encodeToString(dataEncryptionPublicKey.getEncoded());
    }
}
