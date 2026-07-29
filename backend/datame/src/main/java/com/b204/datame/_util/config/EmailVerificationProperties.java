package com.b204.datame._util.config;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;


import java.time.Duration;
@Validated
@ConfigurationProperties(prefix = "datame.auth.email-verification")
public record EmailVerificationProperties(
        @Min(4)
        @Max(10)
        int codeLength,

        @NotNull
        Duration expires
) {

}
