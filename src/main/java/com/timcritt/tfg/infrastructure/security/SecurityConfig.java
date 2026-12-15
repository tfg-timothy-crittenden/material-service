package com.timcritt.tfg.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth

                        // Health, monitoring and API documentation
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/info",
                                "/actuator/prometheus",
                                "/error"
                        ).permitAll()

                        .requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/swagger-ui*/**",
                                "/webjars/**"
                        ).permitAll()

                        // Administrative endpoints, regardless of HTTP method
                        .requestMatchers(
                                "/api/toefl-speaking/sections-summaries",
                                "/api/toefl-speaking/sections-summaries/drafts",
                                "/api/toefl-speaking/material/*/section",
                                "/api/toefl-speaking/material/section/upload",
                                "/api/toefl-speaking/material/section/draft",
                                "/api/toefl-speaking/material/*/publish",
                                "/api/toefl-speaking/material/*"
                        ).hasRole("ADMIN")

                        // Learning resources: authentication and resource-level checks
                        .requestMatchers(HttpMethod.GET,
                                "/api/toefl-speaking/material/*/part/*/question/*",
                                "/api/toefl-speaking/material-nodes/*/assets",
                                "/api/storage/presigned-url"
                        ).authenticated()

                        .requestMatchers(HttpMethod.HEAD,
                                "/api/toefl-speaking/material/*/part/*/question/*",
                                "/api/toefl-speaking/material-nodes/*/assets",
                                "/api/storage/presigned-url"
                        ).authenticated()

                        // Deny any endpoint not explicitly authorised
                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("roles");
        authoritiesConverter.setAuthorityPrefix("");

        JwtAuthenticationConverter authenticationConverter =
                new JwtAuthenticationConverter();

        authenticationConverter.setJwtGrantedAuthoritiesConverter(
                authoritiesConverter);

        return authenticationConverter;
    }
}
