package com.b204.datame._util.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * FastAPI 워커가 내부 콜백을 호출할 때 쓰는 고정 API 키.
 *
 * JWT는 사용자와 서버 사이의 인증이라 워커에게는 발급할 주체가 없다.
 * 서버 대 서버 구간은 배포 시점에 공유하는 고정 키 하나로 인증한다.
 * 값은 .env의 INTERNAL_API_KEY에서 주입되며 저장소에 커밋하지 않는다.
 */
@Validated
@ConfigurationProperties(prefix = "datame.internal")
public record InternalApiProperties(

        // 추측 공격을 막기 위해 32자 이상의 난수 문자열을 쓴다.
        @NotBlank
        @Size(min = 32)
        String apiKey
) {
}
