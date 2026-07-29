package com.b204.datame.user.auth.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.SignUpRequestDto;
import com.b204.datame.user.auth.service.UserAuthService;
import lombok.RequiredArgsConstructor;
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


    // 회원 가입
    @PostMapping("/sign-up")
    public ResponseEntity<ApiResponse<Void>> signUp(@RequestBody SignUpRequestDto signUpRequestDto) {
//        userAuthService.sendEmailVerificationCode(emailRequestDto);
        userAuthService.signUp(signUpRequestDto);
        return ResponseEntity.ok(ApiResponse.success("Email verification code sent."));
    }

    // 이메일 인증 요청
    @PostMapping("/email-verifications")
    public ResponseEntity<ApiResponse<Void>> sendEmailVerificationCode(@RequestBody EmailRequestDto emailRequestDto) {
        userAuthService.sendEmailVerificationCode(emailRequestDto);
        return ResponseEntity.ok(ApiResponse.success("이메일로 코드를 전송하였습니다."));
    }
    
    // 이메일 인증 확인
    @PostMapping("/email-verifications/confirm")
    public ResponseEntity<ApiResponse<Void>> confirmEmailVerificationCode(@RequestBody CodeRequestDto codeRequestDto) {
        userAuthService.confirmEmailVerificationCode(codeRequestDto);
        return ResponseEntity.ok(ApiResponse.success("이메일 인증이 완료되었습니다."));
    }

    // 로그인
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Long>> login(@RequestBody LoginRequestDto loginRequestDto) {
        Long res= userAuthService.login(loginRequestDto);
        return ResponseEntity.ok(ApiResponse.success(res));
    }
}
