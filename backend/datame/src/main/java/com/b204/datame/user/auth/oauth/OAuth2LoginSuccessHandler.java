package com.b204.datame.user.auth.oauth;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.auth.service.AuthTokenService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthTokenService authTokenService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;
    private final ObjectMapper objectMapper;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {
        if (!(authentication.getPrincipal() instanceof SocialOAuth2User oauth2User)) {
            throw new ServletException("지원하지 않는 OAuth2 사용자 타입입니다.");
        }

        AuthTokenResult result = authTokenService.issue(oauth2User.getUserPrincipal());
        response.setStatus(HttpServletResponse.SC_OK);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.addHeader(
                HttpHeaders.SET_COOKIE,
                refreshTokenCookieFactory.create(result.getRefreshToken()).toString()
        );
        objectMapper.writeValue(
                response.getOutputStream(),
                ApiResponse.success(result.toLoginResponse())
        );
    }
}
