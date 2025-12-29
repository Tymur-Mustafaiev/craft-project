package ai.craft.contentgenerationorchestrator.service;

import ai.craft.contentgenerationorchestrator.dto.*;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.enums.Language;
import ai.craft.contentgenerationorchestrator.exception.InvalidGenerationResponseException;
import ai.craft.contentgenerationorchestrator.service.impl.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.List;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrchestrationService {

    private final PromptBuilderService promptBuilder;
    private final GeminiLLMClient llmClient;

    private static final Duration GEMINI_TIMEOUT = Duration.ofMinutes(10);
    private static final int MAX_PARALLELISM = 4;

    // ===========================================================
    // 🔹 STRUCTURE GENERATION
    // ===========================================================
    public Mono<StructureResponse> generateStructure(StructureRequest request, Language lang, DocumentType type) {
        String prompt = promptBuilder.structurePrompt(request.getTopic(), lang, type);

        AbstractGenerationTask<StructureResponse> task =
                new AbstractGenerationTask<>(llmClient, new StructureParser()) {};

        return task.execute(prompt, type, GEMINI_TIMEOUT)
                .map(response -> {
                    if (response.getChapters() == null || response.getChapters().isEmpty()) {
                        throw new InvalidGenerationResponseException(
                                "LLM returned an empty or invalid structure for topic: " + request.getTopic()
                        );
                    }
                    return response;
                })
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(5))
                        .filter(InvalidGenerationResponseException.class::isInstance)
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure())
                );
    }

    // ===========================================================
    // 🔹 SECTION GENERATION
    // ===========================================================
    public Mono<SectionResponse> generateSection(SectionRequest request, Language lang, DocumentType type) {
        String prompt = promptBuilder.sectionPrompt(
                request.getSectionTitle(),
                request.getDocumentTitle(),
                request.getContext(),
                lang,
                type
        );

        AbstractGenerationTask<SectionResponse> task =
                new AbstractGenerationTask<>(llmClient, new SectionParser()) {};
        Mono<SectionResponse> sectionResponse = task.execute(prompt, type, GEMINI_TIMEOUT);

        log.info(sectionResponse.toString());

        return sectionResponse;
    }

    public Mono<IntroConclusionResponse> generateIntroAndConclusion(
            StructureForGenerationRequest request,
            Language lang,
            DocumentType type) {

        if (request == null || request.title() == null || request.title().isBlank()) {
            return Mono.error(new IllegalArgumentException("Structure title cannot be null or blank"));
        }

        // Генерация промпта с новым DTO
        String prompt = promptBuilder.introductionConclusionPrompt(request, lang, type);

        AbstractGenerationTask<IntroConclusionResponse> task =
                new AbstractGenerationTask<>(llmClient, new IntroConclusionParser()) {};

        return task.execute(prompt, type, GEMINI_TIMEOUT)
                .doOnSuccess(resp -> log.info("🪶 Added introduction and conclusion for '{}'", request.title()))
                .doOnError(e -> log.error("❌ Failed to generate introduction/conclusion for '{}': {}", request.title(), e.getMessage(), e));
    }

    public Mono<ChapterContentResponse> generateChapterContent(
            ChapterContentRequest request,
            Language lang,
            DocumentType type) {

        if (request == null || request.title() == null || request.title().isBlank()) {
            return Mono.error(new IllegalArgumentException("Chapter title cannot be null or blank"));
        }

        if (request.topicTitle() == null || request.topicTitle().isBlank()) {
            return Mono.error(new IllegalArgumentException("Topic title cannot be null or blank"));
        }

        String prompt = promptBuilder.chapterContentPrompt(request, lang, type);

        AbstractGenerationTask<ChapterContentResponse> task =
                new AbstractGenerationTask<>(llmClient, new ChapterContentParser()) {};

        return task.execute(prompt, type, GEMINI_TIMEOUT)
                .doOnSuccess(resp -> log.info("📘 Generated content for chapter '{}'", request.title()))
                .doOnError(e -> log.error("❌ Failed to generate content for chapter '{}': {}", request.title(), e.getMessage(), e));
    }


    // ===========================================================
    // 🔹 BATCH GENERATION
    // ===========================================================
    public <T, R> Mono<List<R>> generateBatch(List<T> items, Function<T, Mono<R>> generator) {
        return Flux.fromIterable(items)
                .flatMap(item -> generator.apply(item)
                        .onErrorResume(e -> {
                            log.error("Failed to generate item in batch. Item details: {}. Error: {}", item, e.getMessage());
                            return Mono.empty();
                        }), MAX_PARALLELISM)
                .collectList();
    }

    public Mono<List<SectionResponse>> generateSectionsBatch(List<SectionRequest> requests, Language lang, DocumentType type) {
        return generateBatch(requests, req -> generateSection(req, lang, type));
    }
}
