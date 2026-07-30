package com.b204.datame.user.auth.controller;

import com.b204.datame._util.config.RefreshTokenProperties;
import com.b204.datame._util.response.ApiResponse;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.SignUpRequestDto;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.auth.dto.res.LoginResponseDto;
import com.b204.datame.user.auth.service.UserAuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class UserAuthController {

    private final UserAuthService userAuthService;
    private final RefreshTokenProperties refreshTokenProperties;

    @PostMapping("/sign-up")
    public ResponseEntity<ApiResponse<Void>> signUp(@Valid @RequestBody SignUpRequestDto signUpRequestDto) {
        userAuthService.signUp(signUpRequestDto);
        return ResponseEntity.ok(ApiResponse.success("회원가입에 성공했습니다."));
    }

    @PostMapping("/email-verifications")
    public ResponseEntity<ApiResponse<Void>> sendEmailVerificationCode(
            @Valid @RequestBody EmailRequestDto emailRequestDto
    ) {
        userAuthService.sendEmailVerificationCode(emailRequestDto);
        return ResponseEntity.ok(ApiResponse.success("이메일로 코드를 전송했습니다."));
    }

    @PostMapping("/email-verifications/confirm")
    public ResponseEntity<ApiResponse<Void>> confirmEmailVerificationCode(
            @Valid @RequestBody CodeRequestDto codeRequestDto
    ) {
        userAuthService.confirmEmailVerificationCode(codeRequestDto);
        return ResponseEntity.ok(ApiResponse.success("이메일 인증이 완료되었습니다."));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponseDto>> login(
            @Valid @RequestBody LoginRequestDto loginRequestDto
    ) {
        AuthTokenResult result = userAuthService.login(loginRequestDto);
        return tokenResponse(result);
    }

    @PostMapping("/token/refresh")
    public ResponseEntity<ApiResponse<LoginResponseDto>> refresh(
            HttpServletRequest request
    ) {
        AuthTokenResult result = userAuthService.refresh(findRefreshToken(request));
        return tokenResponse(result);
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
        userAuthService.logout(findRefreshToken(request));

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredRefreshTokenCookie().toString())
                .body(ApiResponse.success("로그아웃되었습니다."));
    }

    private ResponseEntity<ApiResponse<LoginResponseDto>> tokenResponse(AuthTokenResult result) {
        ResponseCookie refreshTokenCookie = ResponseCookie
                .from(refreshTokenProperties.cookieName(), result.getRefreshToken())
                .httpOnly(true)
                .secure(refreshTokenProperties.secure())
                .path(refreshTokenProperties.cookiePath())
                .sameSite(refreshTokenProperties.sameSite())
                .maxAge(refreshTokenProperties.expires())
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString())
                .body(ApiResponse.success(result.toLoginResponse()));
    }

    private ResponseCookie expiredRefreshTokenCookie() {
        return ResponseCookie
                .from(refreshTokenProperties.cookieName(), "")
                .httpOnly(true)
                .secure(refreshTokenProperties.secure())
                .path(refreshTokenProperties.cookiePath())
                .sameSite(refreshTokenProperties.sameSite())
                .maxAge(0)
                .build();
    }

    private String findRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if (refreshTokenProperties.cookieName().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
