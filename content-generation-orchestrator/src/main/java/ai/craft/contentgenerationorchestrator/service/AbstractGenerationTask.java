package ai.craft.contentgenerationorchestrator.service;

import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import reactor.core.publisher.Mono;

import java.time.Duration;

public abstract class AbstractGenerationTask<T> {

    protected final LLMClient llmClient;
    protected final ContentParser<T> parser;

    protected AbstractGenerationTask(LLMClient llmClient, ContentParser<T> parser) {
        this.llmClient = llmClient;
        this.parser = parser;
    }

    public Mono<T> execute(String prompt, DocumentType type, Duration timeout) {
        return llmClient.generate(prompt, timeout)
                .map(raw -> parser.parse(raw, type)); // ✅ Передаём тип документа
    }
}
