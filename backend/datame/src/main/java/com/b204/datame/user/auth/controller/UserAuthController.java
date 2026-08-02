package com.b204.datame.user.auth.controller;

import com.b204.datame._util.config.RefreshTokenProperties;
import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.user.account.dto.req.NicknameRequestDto;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.PasswordChangeRequestDto;
import com.b204.datame.user.auth.dto.req.SignUpRequestDto;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.auth.dto.res.LoginResponseDto;
import com.b204.datame.user.auth.oauth.RefreshTokenCookieFactory;
import com.b204.datame.user.auth.service.UserAuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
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
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    @PostMapping("/sign-up")
    public ResponseEntity<ApiResponse<Void>> signUp(
            @Valid @RequestBody SignUpRequestDto signUpRequestDto
    ) {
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
        return ResponseEntity.ok(ApiResponse.success("이메일 인증을 완료했습니다."));
    }

    @PostMapping("/nickname-validation")
    public ResponseEntity<ApiResponse<Void>> nicknameValidation(
            @Valid @RequestBody NicknameRequestDto nicknameRequestDto
    ) {
        userAuthService.nicknameValidation(nicknameRequestDto);
        return ResponseEntity.ok(ApiResponse.success("사용 가능한 이메일입니다."));
    }

    @PostMapping("/password-resets")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody EmailRequestDto emailRequestDto
    ) {
        userAuthService.resetPassword(emailRequestDto);
        return ResponseEntity.ok(ApiResponse.success("임시 비밀번호를 이메일로 전송했습니다."));
    }

    @PatchMapping("/password-resets")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody PasswordChangeRequestDto requestDto
    ) {
        userAuthService.changePassword(principal.getUserId(), requestDto);
        return ResponseEntity.ok(ApiResponse.success("비밀번호가 변경되었습니다."));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponseDto>> login(
            @Valid @RequestBody LoginRequestDto loginRequestDto
    ) {
        return tokenResponse(userAuthService.login(loginRequestDto));
    }

    @PostMapping("/token/refresh")
    public ResponseEntity<ApiResponse<LoginResponseDto>> refresh(HttpServletRequest request) {
        return tokenResponse(userAuthService.refresh(findRefreshToken(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
        userAuthService.logout(findRefreshToken(request));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.expire().toString())
                .body(ApiResponse.success("로그아웃했습니다."));
    }


    private ResponseEntity<ApiResponse<LoginResponseDto>> tokenResponse(AuthTokenResult result) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshTokenCookieFactory.create(result.getRefreshToken()).toString()
                )
                .body(ApiResponse.success(result.toLoginResponse()));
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
