package com.b204.datame._util.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "datame.auth.jwt")
public record JwtProperties(
        @NotBlank
        String issuer,

        @NotBlank
        @Size(min = 32)
        String secret,

        @NotNull
        Duration accessTokenExpires
) {
}
