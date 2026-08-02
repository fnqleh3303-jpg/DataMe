package com.b204.datame.user.auth.controller;

import com.b204.datame._util.config.RefreshTokenProperties;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.user.auth.dto.req.CodeRequestDto;
import com.b204.datame.user.auth.dto.req.EmailRequestDto;
import com.b204.datame.user.auth.dto.req.LoginRequestDto;
import com.b204.datame.user.auth.dto.req.PasswordChangeRequestDto;
import com.b204.datame.user.auth.dto.res.AuthTokenResult;
import com.b204.datame.user.auth.oauth.RefreshTokenCookieFactory;
import com.b204.datame.user.auth.service.UserAuthService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockCookie;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserAuthControllerTest {

    private final UserAuthService userAuthService = mock(UserAuthService.class);
    private final RefreshTokenProperties refreshTokenProperties = new RefreshTokenProperties(
            "refresh_token",
            "/auth",
            "Strict",
            false,
            Duration.ofDays(14)
    );
    private final RefreshTokenCookieFactory refreshTokenCookieFactory =
            new RefreshTokenCookieFactory(refreshTokenProperties);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new UserAuthController(
                    userAuthService,
                    refreshTokenProperties,
                    refreshTokenCookieFactory
            ))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .build();

    @Test
    void sendEmailVerificationCode() throws Exception {
        String email = "test@example.com";

        mockMvc.perform(post("/auth/email-verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "test@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<EmailRequestDto> captor = ArgumentCaptor.forClass(EmailRequestDto.class);
        verify(userAuthService).sendEmailVerificationCode(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo(email);
    }

    @Test
    void confirmEmailVerificationCode() throws Exception {
        String email = "test@example.com";
        String code = "123456";

        mockMvc.perform(post("/auth/email-verifications/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "test@example.com",
                                  "code": "123456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<CodeRequestDto> captor = ArgumentCaptor.forClass(CodeRequestDto.class);
        verify(userAuthService).confirmEmailVerificationCode(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo(email);
        assertThat(captor.getValue().getCode()).isEqualTo(code);
    }

    @Test
    void resetPassword() throws Exception {
        mockMvc.perform(post("/auth/password-resets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "test@example.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        ArgumentCaptor<EmailRequestDto> captor = ArgumentCaptor.forClass(EmailRequestDto.class);
        verify(userAuthService).resetPassword(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void changePassword() throws Exception {
        AuthenticatedUserPrincipal principal = new AuthenticatedUserPrincipal(
                1L,
                "test@example.com",
                Map.of(),
                List.of()
        );
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of())
        );

        try {
            mockMvc.perform(patch("/auth/password-resets")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "currentPassword": "old-password",
                                      "newPassword": "new-password"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(200));
        } finally {
            SecurityContextHolder.clearContext();
        }

        ArgumentCaptor<PasswordChangeRequestDto> captor =
                ArgumentCaptor.forClass(PasswordChangeRequestDto.class);
        verify(userAuthService).changePassword(eq(1L), captor.capture());
        assertThat(captor.getValue().getCurrentPassword()).isEqualTo("old-password");
        assertThat(captor.getValue().getNewPassword()).isEqualTo("new-password");
    }

    @Test
    void login() throws Exception {
        AuthTokenResult response = AuthTokenResult.builder()
                .accessToken("access-token")
                .tokenType("Bearer")
                .expiresIn(3600)
                .userId(1L)
                .refreshToken("refresh-token")
                .build();
        when(userAuthService.login(org.mockito.ArgumentMatchers.any(LoginRequestDto.class)))
                .thenReturn(response);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "test@example.com",
                                  "password": "password"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.accessToken").value("access-token"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(3600))
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Set-Cookie", org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("refresh_token=refresh-token"),
                                org.hamcrest.Matchers.containsString("Path=/auth")
                        )));

        ArgumentCaptor<LoginRequestDto> captor = ArgumentCaptor.forClass(LoginRequestDto.class);
        verify(userAuthService).login(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("test@example.com");
        assertThat(captor.getValue().getPassword()).isEqualTo("password");
    }

    @Test
    void refresh() throws Exception {
        AuthTokenResult response = AuthTokenResult.builder()
                .accessToken("new-access-token")
                .tokenType("Bearer")
                .expiresIn(3600)
                .userId(1L)
                .refreshToken("new-refresh-token")
                .build();
        when(userAuthService.refresh("refresh-token"))
                .thenReturn(response);

        mockMvc.perform(post("/auth/token/refresh")
                        .cookie(new MockCookie("refresh_token", "refresh-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.accessToken").value("new-access-token"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(3600))
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Set-Cookie", org.hamcrest.Matchers.containsString("refresh_token=new-refresh-token")));

        verify(userAuthService).refresh("refresh-token");
    }

    @Test
    void logout() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .cookie(new MockCookie("refresh_token", "refresh-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Set-Cookie", org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("refresh_token="),
                                org.hamcrest.Matchers.containsString("Path=/auth"),
                                org.hamcrest.Matchers.containsString("Max-Age=0")
                        )));

        verify(userAuthService).logout("refresh-token");
    }
}
