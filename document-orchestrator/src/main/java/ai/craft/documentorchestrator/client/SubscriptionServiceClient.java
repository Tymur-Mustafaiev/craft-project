package ai.craft.documentorchestrator.client;

import ai.craft.documentorchestrator.dto.subscription.UserLimitDocumentGenDto;
import ai.craft.documentorchestrator.dto.subscription.UserLimitDocumentRegenDto;
import ai.craft.documentorchestrator.dto.subscription.UserLimitStructureRegenDto;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

@HttpExchange("/api/v1/limits")
public interface SubscriptionServiceClient {

    @GetExchange("/{userId}/structure-regeneration")
    Mono<UserLimitStructureRegenDto> getStructureRegenerationLimit(@PathVariable("userId") Long userId);

    @GetExchange("/{userId}/document-regeneration")
    Mono<UserLimitDocumentRegenDto> getDocumentRegenerationLimit(@PathVariable("userId") Long userId);

    @GetExchange("/{userId}/document-generation")
    Mono<UserLimitDocumentGenDto> getDocumentGenerationLimit(@PathVariable("userId") Long userId);

    @PostExchange("/{userId}/consume-structure-regeneration")
    Mono<Void> consumeStructureRegeneration(@PathVariable("userId") Long userId);

    @PostExchange("/{userId}/consume-document-regeneration")
    Mono<Void> consumeDocumentRegeneration(@PathVariable("userId") Long userId);

    @PostExchange("/{userId}/consume-document-generation")
    Mono<Void> consumeDocumentGeneration(@PathVariable("userId") Long userId);
}
