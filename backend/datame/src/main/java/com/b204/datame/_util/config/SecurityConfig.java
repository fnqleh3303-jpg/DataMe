package com.b204.datame._util.config;

import com.b204.datame._util.security.converter.DataMeJwtPrincipalConverter;
import com.b204.datame._util.security.RevokedUserJwtValidator;
import com.b204.datame.user.auth.oauth.OAuth2LoginFailureHandler;
import com.b204.datame.user.auth.oauth.OAuth2LoginSuccessHandler;
import com.b204.datame.user.auth.oauth.RedisOAuth2AuthorizationRequestRepository;
import com.b204.datame.user.auth.oauth.SocialOAuth2UserService;
import com.b204.datame.user.auth.oauth.StatelessOAuth2AuthorizedClientRepository;
import com.b204.datame.user.domain.UserRoleType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.List;

@Configuration
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration
    ) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            RedisOAuth2AuthorizationRequestRepository authorizationRequestRepository,
            StatelessOAuth2AuthorizedClientRepository authorizedClientRepository,
            SocialOAuth2UserService socialOAuth2UserService,
            OAuth2LoginSuccessHandler oauth2LoginSuccessHandler,
            OAuth2LoginFailureHandler oauth2LoginFailureHandler
    ) throws Exception {
        http
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/auth/sign-up",
                                "/auth/login",
                                "/auth/oauth/**",
                                "/auth/token/refresh",
                                "/auth/email-verifications/**",
                                "/auth/nickname-validation",
                                // Swagger
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/password-resets").permitAll()
                        // 공유 링크 방문자는 로그인하지 않아도 공개된 프로필을 조회할 수 있다.
                        .requestMatchers(HttpMethod.GET, "/users/*/public-profile").permitAll()
                        .requestMatchers(HttpMethod.GET, "/users/*/public-chats").permitAll()
                        .requestMatchers(HttpMethod.GET, "/users/*/public-chats/*").permitAll()

                        .requestMatchers("/admin/**").hasRole(UserRoleType.ADMIN.name())
                        .anyRequest().authenticated()
                )
                .oauth2Login(oauth2 -> oauth2
                        .authorizedClientRepository(authorizedClientRepository)
                        .authorizationEndpoint(authorization -> authorization
                                .baseUri("/auth/oauth")
                                .authorizationRequestRepository(authorizationRequestRepository)
                        )
                        .redirectionEndpoint(redirection -> redirection
                                .baseUri("/auth/oauth/callback/*")
                        )
                        .userInfoEndpoint(userInfo -> userInfo
                                .userService(socialOAuth2UserService)
                        )
                        .successHandler(oauth2LoginSuccessHandler)
                        .failureHandler(oauth2LoginFailureHandler)
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                );

        return http.build();
    }
    @Bean
    public SecretKey jwtSecretKey(JwtProperties jwtProperties) {
        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder()
                    .decode(jwtProperties.secret());

        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "JWT_SECRET must be valid Base64",
                    e
            );
        }

        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET must contain at least 32 bytes"
            );
        }

        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
//        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(
            SecretKey jwtSecretKey,
            JwtProperties jwtProperties,
            RevokedUserJwtValidator revokedUserJwtValidator) {

        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> defaultValidator =
                JwtValidators.createDefaultWithIssuer(jwtProperties.issuer());
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                defaultValidator,
                revokedUserJwtValidator
        ));

        return jwtDecoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(
            DataMeJwtPrincipalConverter principalConverter

    ) {
        // jwt에서 커스텀 principal을 생성
        JwtAuthenticationConverter authenticationConverter =
                new JwtAuthenticationConverter();
        authenticationConverter.setJwtPrincipalConverter(
                principalConverter
        );
        // 권한 목록을 이미 앞에서 넣었으므로 빈 리스트를 반환
        authenticationConverter.setJwtGrantedAuthoritiesConverter(
                jwt -> List.of()
        );

        return authenticationConverter;
    }

//    private SecretKey createSecretKey(JwtProperties jwtProperties) {
//        return new SecretKeySpec(
//                Base64.getDecoder().decode(jwtProperties.secret().getBytes(StandardCharsets.UTF_8))
//                ,
//                "HmacSHA256"
//        );
//    }
}
