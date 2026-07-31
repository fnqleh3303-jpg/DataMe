package com.b204.datame.analysis.dto.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public class AnalysisJobCreateRequest {

    @NotNull(message = "jobId는 필수 입력 값입니다.")
    private Long jobId;

    // AES-GCM 암호문. base64로 받아 서비스에서 디코딩한다.
    @NotBlank(message = "암호문은 필수 입력 값입니다.")
    private String cryptText;

    // AES-GCM nonce 12바이트의 base64.
    @NotBlank(message = "IV는 필수 입력 값입니다.")
    private String iv;

    // RSA 공개키로 감싼 AES 키의 base64. 평문 키가 아니다.
    @NotBlank(message = "암호화된 AES 키는 필수 입력 값입니다.")
    private String aesKey;

    @NotNull(message = "관계 선택은 필수 입력 값입니다.")
    private Long relationId;
}
