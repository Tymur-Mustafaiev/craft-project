package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.client.SubscriptionServiceClient;
import ai.craft.documentorchestrator.dto.subscription.UserLimitDocumentGenDto;
import ai.craft.documentorchestrator.dto.subscription.UserLimitDocumentRegenDto;
import ai.craft.documentorchestrator.dto.subscription.UserLimitStructureRegenDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionServiceClient subscriptionServiceClient;

    private static final Duration TIMEOUT = Duration.ofSeconds(2);
    private static final Retry RETRY = Retry.fixedDelay(3, Duration.ofSeconds(1));

    /** ================= GET лимитов ================= */

    public Mono<UserLimitStructureRegenDto> getStructureRegenerationLimit(Long userId) {
        return subscriptionServiceClient.getStructureRegenerationLimit(userId)
                .timeout(TIMEOUT)
                .retryWhen(RETRY)
                .onErrorMap(e -> new RuntimeException("Failed to fetch structure regeneration limit for user " + userId, e));
    }

    public Mono<UserLimitDocumentRegenDto> getDocumentRegenerationLimit(Long userId) {
        return subscriptionServiceClient.getDocumentRegenerationLimit(userId)
                .timeout(TIMEOUT)
                .retryWhen(RETRY)
                .onErrorMap(e -> new RuntimeException("Failed to fetch document regeneration limit for user " + userId, e));
    }

    public Mono<UserLimitDocumentGenDto> getDocumentGenerationLimit(Long userId) {
        return subscriptionServiceClient.getDocumentGenerationLimit(userId)
                .timeout(TIMEOUT)
                .retryWhen(RETRY)
                .onErrorMap(e -> new RuntimeException("Failed to fetch document generation limit for user " + userId, e));
    }

    /** ================= POST consume лимитов ================= */

    public Mono<Void> consumeStructureRegeneration(Long userId) {
        return subscriptionServiceClient.consumeStructureRegeneration(userId)
                .timeout(TIMEOUT)
                .retryWhen(RETRY)
                .onErrorMap(e -> new RuntimeException("Failed to consume structure regeneration limit for user " + userId, e));
    }

    public Mono<Void> consumeDocumentRegeneration(Long userId) {
        return subscriptionServiceClient.consumeDocumentRegeneration(userId)
                .timeout(TIMEOUT)
                .retryWhen(RETRY)
                .onErrorMap(e -> new RuntimeException("Failed to consume document regeneration limit for user " + userId, e));
    }

    public Mono<Void> consumeDocumentGeneration(Long userId) {
        return subscriptionServiceClient.consumeDocumentGeneration(userId)
                .timeout(TIMEOUT)
                .retryWhen(RETRY)
                .onErrorMap(e -> new RuntimeException("Failed to consume document generation limit for user " + userId, e));
    }
}
