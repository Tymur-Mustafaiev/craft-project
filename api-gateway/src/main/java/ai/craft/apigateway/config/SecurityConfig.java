package ai.craft.apigateway.config;

import ai.craft.apigateway.filter.JwtTokenAuthenticationFilter;
import ai.craft.craftaisecuritystarter.grpc.AuthGrpcClient;
import ai.craft.craftaisecuritystarter.jwt.JwtTokenDataExtractor;
import ai.craft.craftaisecuritystarter.jwt.JwtTokenDecoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {


    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(ServerHttpSecurity.CorsSpec::disable) // ⚠ отключаем автоматический CORS
                .authorizeExchange(auth -> auth
                        .pathMatchers("/api/v1/auth/**", "/api/v1/auth/oauth2/**").permitAll()
                        .pathMatchers("/api/v1/**").permitAll()
                        .pathMatchers("/health", "/actuator/**").permitAll()
                        .anyExchange().permitAll()
                )
                .build();
    }
}


