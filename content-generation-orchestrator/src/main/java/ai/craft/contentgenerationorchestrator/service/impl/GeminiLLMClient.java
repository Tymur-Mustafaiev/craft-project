package ai.craft.contentgenerationorchestrator.service.impl;

import ai.craft.contentgenerationorchestrator.client.GeminiServiceClient;
import ai.craft.contentgenerationorchestrator.dto.GeminiRequest;
import ai.craft.contentgenerationorchestrator.service.LLMClient;
import ai.craft.contentgenerationorchestrator.exception.EmptyContentException;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.reactor.ratelimiter.operator.RateLimiterOperator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
@Slf4j
public class GeminiLLMClient implements LLMClient {

    private final GeminiServiceClient geminiServiceClient;

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10);
    private static final int MAX_RETRIES = 3;
    private static final long BASE_RETRY_DELAY_MS = 3000; // базовая задержка для экспоненциального backoff

    private static final RateLimiter GEMINI_RATE_LIMITER = RateLimiter.of("geminiLimiter",
            io.github.resilience4j.ratelimiter.RateLimiterConfig.custom()
                    .limitForPeriod(10)
                    .limitRefreshPeriod(Duration.ofMinutes(1))
                    .timeoutDuration(Duration.ofSeconds(600))
                    .build());

    @Override
    public Mono<String> generate(String prompt, Duration timeout) {
        Duration effectiveTimeout = timeout != null ? timeout : DEFAULT_TIMEOUT;
        return Mono.defer(() -> attemptGenerate(prompt, effectiveTimeout, 1))
                .doOnSubscribe(s -> log.info("🚀 Starting generation with Gemini. Timeout = {} sec", effectiveTimeout.toSeconds()));
    }

    private Mono<String> attemptGenerate(String prompt, Duration timeout, int attempt) {
        Instant start = Instant.now();

        return geminiServiceClient.generate(new GeminiRequest(prompt))
                // 1. Применяем RateLimiter
                .transformDeferred(RateLimiterOperator.of(GEMINI_RATE_LIMITER))

                // 2. Устанавливаем клиентский таймаут
                .timeout(timeout)

                // 3. Обрабатываем успешный ответ
                .map(resp -> {
                    String text = clean(resp.getText());

                    // Проверка на пустой ответ
                    if (text.isEmpty()) {
                        log.warn("⚠️ Gemini returned content that became empty after cleaning.");
                        throw new EmptyContentException("LLM returned empty or unparseable content.");
                    }

                    // Логируем успешный ответ
                    log.info("✅ Gemini responded in {} sec, text length = {} chars",
                            Duration.between(start, Instant.now()).toSeconds(), text.length());
                    return text;
                })

                // 4. Обработка ошибок с выборочным повтором
                .onErrorResume(e -> {
                    boolean shouldRetry = isRetryableError(e);
                    if (shouldRetry && attempt < MAX_RETRIES) {
                        long delay = BASE_RETRY_DELAY_MS * (long) Math.pow(2, attempt - 1); // экспоненциальный backoff
                        log.warn("Attempt {}/{} failed ({}: {}). Retrying after {} ms...",
                                attempt, MAX_RETRIES, e.getClass().getSimpleName(), e.getMessage(), delay);
                        return Mono.delay(Duration.ofMillis(delay))
                                .flatMap(ignored -> attemptGenerate(prompt, timeout, attempt + 1));
                    } else {
                        log.error("❌ Final attempt {} failed. Error type: {}, message: {}",
                                attempt, e.getClass().getSimpleName(), e.getMessage(), e);
                        return Mono.error(e);
                    }
                });
    }

    /** Determines if the request should be retried */
    private boolean isRetryableError(Throwable e) {
        // 1. Server overloaded (503)
        if (e instanceof WebClientResponseException ex && ex.getStatusCode().value() == 503) return true;

        // 2. Too many requests (429)
        if (e instanceof WebClientResponseException ex && ex.getStatusCode().value() == 429) return true;

        // 3. Timeout (transient issue)
        if (e instanceof TimeoutException) return true;

        // 4. RateLimiter rejected request — transient, should retry
        return e instanceof RequestNotPermitted;
    }

    private String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("(?s)```\\w*\\n", "")
                .replaceAll("```", "")
                .replaceAll("\\u00A0", " ")
                .replaceAll("[\\p{C}&&[^\r\n\t]]+", "")
                .trim();
    }
}
