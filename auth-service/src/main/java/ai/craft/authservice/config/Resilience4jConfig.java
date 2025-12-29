package ai.craft.authservice.config;

import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class Resilience4jConfig {

    @Bean
    public RateLimiterRegistry rateLimiterRegistry() {
        RateLimiterConfig defaultConfig = RateLimiterConfig.custom()
                .limitForPeriod(10)          // кол-во разрешённых вызовов
                .limitRefreshPeriod(Duration.ofSeconds(1)) // период обновления лимита
                .timeoutDuration(Duration.ofMillis(0))     // таймаут ожидания разрешения
                .build();

        return RateLimiterRegistry.of(defaultConfig);
    }
}
