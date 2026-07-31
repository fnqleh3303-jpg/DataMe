package com.b204.datame._util.security;

import com.b204.datame._util.config.InternalApiProperties;
import com.b204.datame._util.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * FastAPI 워커의 내부 콜백을 고정 API 키로 인증한다.
 *
 * 빈으로 등록하면 Boot가 모든 요청에 자동 등록하므로
 * InternalApiSecurityConfig에서 직접 생성해 /internal/** 체인에만 넣는다.
 */
@Slf4j
@RequiredArgsConstructor
public class InternalApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Internal-Api-Key";

    // 사용자 권한(UserRoleType)과 섞이지 않게 내부 호출 전용 이름을 쓴다.
    private static final String INTERNAL_ROLE = "ROLE_INTERNAL";

    private static final String PRINCIPAL_NAME = "internal-worker";

    private final InternalApiProperties internalApiProperties;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (!matchesConfiguredKey(request.getHeader(HEADER_NAME))) {
            log.warn("내부 API 키 인증 실패. path={}", request.getRequestURI());
            writeUnauthorized(response);
            return;
        }

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        PRINCIPAL_NAME,
                        null,
                        List.of(new SimpleGrantedAuthority(INTERNAL_ROLE))
                )
        );

        filterChain.doFilter(request, response);
    }

    // equals는 앞자리부터 끊어서 타이밍으로 키를 추측당한다.
    private boolean matchesConfiguredKey(String presentedKey) {
        if (presentedKey == null) {
            return false;
        }
        return MessageDigest.isEqual(
                presentedKey.getBytes(StandardCharsets.UTF_8),
                internalApiProperties.apiKey().getBytes(StandardCharsets.UTF_8)
        );
    }

    // 시큐리티 체인 밖에서 응답하므로 공용 ApiResponse 형식을 직접 만든다.
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(
                objectMapper.writeValueAsString(
                        ApiResponse.error(HttpStatus.UNAUTHORIZED.value(), "내부 API 인증에 실패했습니다.")
                )
        );
    }
}
