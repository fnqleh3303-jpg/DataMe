package com.b204.datame.user.auth.oauth;

import com.b204.datame._util.config.RefreshTokenProperties;
import com.b204.datame._util.config.SocialLoginProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class RedisOAuth2AuthorizationRequestRepository
        implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    private final SocialLoginProperties socialLoginProperties;
    private static final String KEY_PREFIX = "oauth2-authorization-request:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern REQUEST_ID_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private final StringRedisTemplate redisTemplate;
    private final RefreshTokenProperties refreshTokenProperties;

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        String requestId = findCookie(request);
        if (requestId == null) {
            return null;
        }

        String serializedRequest = redisTemplate.opsForValue().get(createKey(requestId));
        return serializedRequest == null ? null : deserialize(serializedRequest);
    }

    @Override
    public void saveAuthorizationRequest(
            OAuth2AuthorizationRequest authorizationRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        if (authorizationRequest == null) {
            removeAuthorizationRequest(request, response);
            return;
        }

        deleteExistingRequest(request);
        String requestId = generateRequestId();
        redisTemplate.opsForValue().set(
                createKey(requestId),
                serialize(authorizationRequest),
                socialLoginProperties.expires()
        );
        response.addHeader(HttpHeaders.SET_COOKIE, requestCookie(requestId, socialLoginProperties.expires()).toString());
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        OAuth2AuthorizationRequest authorizationRequest = loadAuthorizationRequest(request);
        String requestId = findCookie(request);
        if (requestId != null) {
            redisTemplate.delete(createKey(requestId));
        }
        response.addHeader(HttpHeaders.SET_COOKIE, requestCookie("", Duration.ZERO).toString());
        return authorizationRequest;
    }

    private void deleteExistingRequest(HttpServletRequest request) {
        String requestId = findCookie(request);
        if (requestId != null) {
            redisTemplate.delete(createKey(requestId));
        }
    }

    private String findCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if (socialLoginProperties.cookieName().equals(cookie.getName())) {
                String value = cookie.getValue();
                return REQUEST_ID_PATTERN.matcher(value).matches() ? value : null;
            }
        }
        return null;
    }

    private ResponseCookie requestCookie(String value, Duration maxAge) {
        return ResponseCookie.from(socialLoginProperties.cookieName(), value)
                .httpOnly(true)
                .secure(refreshTokenProperties.secure())
                .sameSite("Lax")
                .path(socialLoginProperties.requestCookiePath())
                .maxAge(maxAge)
                .build();
    }

    private String createKey(String requestId) {
        return KEY_PREFIX + requestId;
    }

    private String generateRequestId() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String serialize(OAuth2AuthorizationRequest authorizationRequest) {
        try (
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                ObjectOutputStream objectOutput = new ObjectOutputStream(output)
        ) {
            objectOutput.writeObject(authorizationRequest);
            objectOutput.flush();
            return Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException("OAuth2 인가 요청을 저장할 수 없습니다.", exception);
        }
    }

    private OAuth2AuthorizationRequest deserialize(String value) {
        byte[] bytes = Base64.getDecoder().decode(value);
        try (
                ByteArrayInputStream input = new ByteArrayInputStream(bytes);
                ObjectInputStream objectInput = new ObjectInputStream(input)
        ) {
            Object authorizationRequest = objectInput.readObject();
            if (authorizationRequest instanceof OAuth2AuthorizationRequest oauth2AuthorizationRequest) {
                return oauth2AuthorizationRequest;
            }
            throw new IllegalStateException("저장된 OAuth2 인가 요청 형식이 올바르지 않습니다.");
        } catch (IOException | ClassNotFoundException exception) {
            throw new IllegalStateException("OAuth2 인가 요청을 읽을 수 없습니다.", exception);
        }
    }
}
