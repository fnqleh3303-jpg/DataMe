package com.b204.datame._util.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
@Validated
@ConfigurationProperties(prefix = "datame.oauth2")
public record SocialLoginProperties(
        @NotBlank
        String successUrl,
        @NotBlank
        String failureUrl,
        @NotBlank
        String requestCookiePath,

        @NotBlank
        String cookieName,

        @NotNull
        Duration expires
){

}
