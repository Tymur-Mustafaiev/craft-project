package ai.craft.apigateway.filter;

import ai.craft.craftaisecuritystarter.jwt.JwtTokenDataExtractor;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.text.ParseException;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

public record JwtTokenAuthenticationFilter(JwtTokenDataExtractor jwtTokenDataExtractor) implements WebFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenAuthenticationFilter.class);

    @Override
    public @NonNull Mono<Void> filter(@NonNull ServerWebExchange exchange, @NonNull WebFilterChain chain) {
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            logger.warn("Missing or invalid Authorization header");
            return chain.filter(exchange); // пускаем дальше, но без аутентификации
        }

        String token = authHeader.substring(7);

        try {
            JWTClaimsSet claims = jwtTokenDataExtractor.getAllClaims(token);

            if (claims == null) {
                logger.error("Token claims are null");
                return unauthorized(exchange);
            }

            // Проверка срока действия токена
            Date expiration = claims.getExpirationTime();
            if (expiration != null && expiration.before(new Date())) {
                logger.error("Token expired");
                return unauthorized(exchange);
            }

            Long userId = Long.parseLong(claims.getSubject());
            List<String> roles = claims.getStringListClaim("roles");

            var authorities = roles != null
                    ? roles.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList())
                    : List.<SimpleGrantedAuthority>of();

            var authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities);

            var securityContext = new SecurityContextImpl(authentication);

            return chain.filter(exchange)
                    .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(Mono.just(securityContext)));

        } catch (JOSEException | ParseException e) {
            logger.error("Failed to parse/validate token", e);
            return unauthorized(exchange);
        } catch (Exception e) {
            logger.error("Unexpected error during JWT validation", e);
            return unauthorized(exchange);
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }
}
