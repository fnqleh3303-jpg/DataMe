package com.b204.datame.user.auth.oauth;

import com.b204.datame._util.config.SocialLoginProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
@Slf4j
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final SocialLoginProperties socialLoginProperties;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        log.warn(
                "OAuth2 login failed ({}); redirecting to {}",
                exception.getClass().getSimpleName(),
                socialLoginProperties.failureUrl()
        );
        response.sendRedirect(socialLoginProperties.failureUrl());
    }
}
