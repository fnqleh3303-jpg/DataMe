package com.b204.datame._util.config;

import com.b204.datame._util.security.InternalApiKeyFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * FastAPI 워커 전용 시큐리티 체인.
 *
 * SecurityConfig는 anyRequest().authenticated()로 JWT를 요구하므로
 * /internal/**만 먼저 잡아 고정 API 키로 인증한다.
 */
@Configuration
public class InternalApiSecurityConfig {

    // SecurityConfig보다 먼저 매칭돼야 하므로 우선순위를 앞에 둔다.
    @Bean
    @Order(1)
    public SecurityFilterChain internalApiSecurityFilterChain(
            HttpSecurity http,
            InternalApiProperties internalApiProperties,
            ObjectMapper objectMapper
    ) throws Exception {
        http
                .securityMatcher("/internal/**")

                .csrf(csrf -> csrf.disable())

                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        new InternalApiKeyFilter(internalApiProperties, objectMapper),
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
