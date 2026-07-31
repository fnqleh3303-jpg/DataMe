package com.b204.datame.analysis.dto.res;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AnalysisJobKeyResponse {

    // SPKI DER을 base64로 인코딩한 RSA 공개키. PEM 헤더와 개행은 없다.
    private String rsaKey;

    // AES-GCM 인증에 사용할 AAD. jobId를 십진 문자열로 준다.
    private String aad;

    public static AnalysisJobKeyResponse from(AnalysisJobEntity entity, String rsaKey) {
        return new AnalysisJobKeyResponse(
                rsaKey, String.valueOf(entity.getId())
        );
    }
}
