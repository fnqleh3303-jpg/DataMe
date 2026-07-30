package com.b204.datame._util.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "datame.auth.refresh-token")
public record RefreshTokenProperties(
        @NotBlank
        String cookieName,

        @NotBlank
        String cookiePath,

        @NotBlank
        String sameSite,

        boolean secure,

        @NotNull
        Duration expires
) {
}
