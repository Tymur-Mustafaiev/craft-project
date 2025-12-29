package ai.craft.contentgenerationorchestrator.service;

import reactor.core.publisher.Mono;
import java.time.Duration;

public interface LLMClient {
    Mono<String> generate(String prompt, Duration timeout);
}

