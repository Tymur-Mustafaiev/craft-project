package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.client.ContentGenerationOrchestratorClient;
import ai.craft.documentorchestrator.config.DocumentGenerationProperties;
import ai.craft.documentorchestrator.dto.*;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.repository.DocumentRepository;
import ai.craft.documentorchestrator.service.strategy.DocumentGenerationStrategy;
import ai.craft.documentorchestrator.service.strategy.DocumentGenerationStrategyFactory;
import ai.craft.documentorchestrator.util.DocumentMapper;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class GenerationPipeline {

    private final ContentGenerationOrchestratorClient generationClient;
    private final ContentGenerationService contentService;
    private final PersistenceService persistenceService;
    private final DocumentGenerationStrategyFactory strategyFactory;
    private final LanguageDetectionService languageDetectionService;
    private final FormattingServiceAdapter formattingAdapter;
    private final DocumentGenerationProperties properties;
    private final DocumentRepository documentRepository;
    private final StructureGenerationService structureGenerationService;

    private static final Duration CALL_TIMEOUT = Duration.ofMinutes(60);
    private static final int MAX_PARALLEL_SECTIONS = 3;
    private static final int RECOVERY_ATTEMPTS = 3;

    /**
     * Проверка, является ли ошибка временной и подлежащей ретраю.
     */
    private static boolean isRetryableError(Throwable e) {
        if (e instanceof WebClientResponseException ex && (ex.getStatusCode().value() == 503 || ex.getStatusCode().value() == 429))
            return true;
        if (e instanceof TimeoutException)
            return true;
        return e instanceof RequestNotPermitted;
    }

    /**
     * Helper для всех внешних вызовов: централизованный retry + timeout + логирование
     */
    private <T> Mono<T> withRetry(String operationName, Mono<T> action) {
        String traceId = UUID.randomUUID().toString();
        Instant overallStart = Instant.now();

        Retry retrySpec = Retry.backoff(3, Duration.ofSeconds(2))
                .maxBackoff(Duration.ofSeconds(10))
                .filter(GenerationPipeline::isRetryableError)
                .doBeforeRetry(signal -> log.warn("🔁 [{}] Retry attempt #{} for operation '{}', last error: {}",
                        traceId, signal.totalRetriesInARow() + 1, operationName, signal.failure().getMessage()))
                .onRetryExhaustedThrow((spec, signal) -> signal.failure());

        return action
                .timeout(CALL_TIMEOUT)
                .retryWhen(retrySpec)
                .doOnSubscribe(sub -> log.info("🚀 [{}] Starting operation: {}", traceId, operationName))
                .doOnError(e -> log.error("❌ [{}] Operation '{}' failed after {} ms: {}", traceId, operationName,
                        Duration.between(overallStart, Instant.now()).toMillis(), e.getMessage(), e))
                .doOnSuccess(res -> log.info("✅ [{}] Operation '{}' completed successfully in {} ms",
                        traceId, operationName, Duration.between(overallStart, Instant.now()).toMillis()));
    }

    public Mono<Void> runWithStructure(Long documentId) {
        if (documentId == null) return Mono.error(new IllegalArgumentException("document id is null"));

        Instant start = Instant.now();

        // Извлекаем документ и его структуру
        return Mono.fromCallable(() -> documentRepository.findWithAllRelations(documentId)
                        .orElseThrow(() -> new RuntimeException("Document not found: " + documentId)))
                .flatMap(document -> {
                    StructureResponse structure = DocumentMapper.toStructureResponse(document);
                    String lang = languageDetectionService.detectLanguage(structure.getTitle());
                    DocumentGenerationStrategy strategy = strategyFactory.getStrategy(document.getType());

                    return applyStrategy(structure, strategy, document.getType(), lang)
                            .flatMap(struct -> structureGenerationService.persistStructure(document, struct)
                                    .thenReturn(struct))
                            .flatMap(struct -> generateFullPipeline(documentId, struct, lang, document.getType()))
                            .doOnSuccess(ignored -> log.info("✅ Document {} COMPLETED (with structure) in {} ms",
                                    documentId, Duration.between(start, Instant.now()).toMillis()));
                })
                .onErrorResume(e -> handleFailure(documentId, e).then(Mono.error(e)));
    }

    // -------------------- Internal Pipeline --------------------

    private Mono<StructureResponse> generateStructureStep(Long documentId, String topic, String lang, DocumentType type) {
        return withRetry("generateStructure(" + topic + ")",
                generationClient.generateStructure(new StructureRequest(topic), lang, type))
                .onErrorResume(e -> {
                    log.error("❌ FATAL: Structure generation failed for document {}: {}. Pipeline will be marked FAILED.",
                            documentId, e.getMessage(), e);
                    // Вместо возврата пустого Fallback-объекта, явно пробрасываем ошибку для остановки пайплайна.
                    return Mono.error(new IllegalStateException("Structure generation failed after all retries: " + e.getMessage()));
                });
    }


    private Mono<StructureResponse> applyStrategy(StructureResponse base, DocumentGenerationStrategy strategy,
                                                  DocumentType type, String lang) {
        return strategy.generate(base, type)
                .doOnSuccess(v -> log.info("📌 Strategy '{}' applied for '{}' (lang={})", type.name(), base.getTitle(), lang));
    }


    private Mono<Void> generateFullPipeline(Long documentId,
                                            StructureResponse baseStructure,
                                            String lang,
                                            DocumentType type) {

        log.info("🚀 Starting full content generation for document {}...", documentId);

        return persistenceService.updateStatus(documentId, DocumentStatus.GENERATING_CONTENT)

                .then(Mono.defer(() ->
                        contentService.generateIntroductionAndConclusion(documentId, type, lang)
                                .doOnSuccess(v -> log.info("🪶 Intro & Conclusion generated for document {}", documentId))
                                .onErrorResume(e -> {
                                    log.error("⚠️ Failed to generate intro/conclusion for doc={}: {}", documentId, e.getMessage());
                                    // Не прерываем пайплайн, просто продолжаем
                                    return Mono.empty();
                                })
                ))

                .then(Mono.defer(() -> contentService.generateAllChaptersContent(documentId, type, lang)
                        .doOnSuccess(v -> log.info("📝 All chapters content generated for document {}", documentId))
                        .onErrorResume(e -> {
                            log.error("⚠️ Failed to generate chapters content for doc={}: {}", documentId, e.getMessage());
                            return Mono.empty();
                        })
                ))


                // Подгружаем актуальную структуру
                .then(persistenceService.getDocumentById(documentId))
                .map(DocumentMapper::toStructureResponse)

                // Генерация секций
                .then(generateSections(documentId, baseStructure, type, lang).then())

                // Сохраняем структуру после генерации секций
                .then(Mono.defer(() ->
                        structureGenerationService.persistStructure(documentId, baseStructure, DocumentStatus.CONTENT_GENERATED)
                ))

                // Подгружаем свежие данные
                .then(persistenceService.getDocumentById(documentId))
                .map(DocumentMapper::toStructureResponse)

                // Восстанавливаем незавершённые секции
                .flatMap(freshStructure -> persistenceService.updateStatus(documentId, DocumentStatus.CONTENT_RECOVERING)
                        .then(recoverIncompleteSections(documentId, freshStructure, type, lang, RECOVERY_ATTEMPTS))
                        .then(persistenceService.getDocumentById(documentId))
                        .map(DocumentMapper::toStructureResponse)
                        .flatMap(updatedStructure -> {
                            var typeConfig = properties.getTypes().get(type.name());
                            List<SectionDto> remainingIncomplete = updatedStructure.getChapters().stream()
                                    .flatMap(ch -> ch.getSections().stream())
                                    .filter(sec -> !isSectionFilled(sec, typeConfig))
                                    .toList();

                            return (remainingIncomplete.isEmpty()
                                    ? formattingPhase(documentId)
                                    .then(persistenceService.updateStatus(documentId, DocumentStatus.COMPLETED))
                                    .doOnSuccess(v -> log.info("🎯 Document {} fully generated and marked COMPLETED", documentId))
                                    : structureGenerationService.persistStructure(documentId, updatedStructure, DocumentStatus.CONTENT_PARTIALLY_GENERATED)
                                    .then(formattingPhase(documentId))
                                    .then(persistenceService.updateStatus(documentId, DocumentStatus.PARTIALLY_COMPLETED))
                                    .doOnSuccess(v -> log.warn("⚠️ Document {} remains partially incomplete after recovery. Remaining sections: {}",
                                            documentId, remainingIncomplete.stream().map(SectionDto::getTitle).toList()))
                            );
                        })
                )

                // Ошибка пайплайна
                .onErrorResume(e -> {
                    log.error("❌ Error during document generation {}: {}", documentId, e.getMessage(), e);
                    return persistenceService.updateStatus(documentId, DocumentStatus.FAILED)
                            .then(Mono.error(e));
                });
    }


    private Mono<Void> recoverIncompleteSections(Long documentId,
                                                 StructureResponse baseStructure,
                                                 DocumentType type,
                                                 String lang,
                                                 int attemptsLeft) {

        return Mono.defer(() -> {
            var typeConfig = properties.getTypes().get(type.name());

            List<SectionDto> incomplete = baseStructure.getChapters().stream()
                    .flatMap(ch -> ch.getSections().stream())
                    .filter(sec -> !isSectionFilled(sec, typeConfig))
                    .toList();

            if (incomplete.isEmpty()) {
                log.info("✅ No incomplete sections for document {} — recovery not required.", documentId);
                return Mono.empty();
            }

            log.warn("⚠️ Document {} has {} incomplete sections (attemptsLeft={}).",
                    documentId, incomplete.size(), attemptsLeft);

            if (attemptsLeft <= 0) {
                log.error("⛔ Recovery attempts exhausted for document {}.", documentId);
                return persistenceService.updateStatus(documentId, DocumentStatus.CONTENT_RECOVERY_FAILED)
                        .then(Mono.empty());
            }

            return persistenceService.updateStatus(documentId, DocumentStatus.CONTENT_RECOVERING)
                    .thenMany(Flux.fromIterable(incomplete)
                            .flatMap(section ->
                                            regenerateSection(documentId, section, lang, type)
                                                    .doOnSuccess(s -> log.info("♻️ Recovered section '{}' (doc={})", section.getTitle(), documentId))
                                                    .onErrorResume(e -> {
                                                        log.error("❌ Failed to recover section '{}' (doc={}): {}", section.getTitle(), documentId, e.getMessage());
                                                        return Mono.empty();
                                                    }),
                                    MAX_PARALLEL_SECTIONS
                            )
                    )
                    .then(structureGenerationService.persistStructure(documentId, baseStructure, DocumentStatus.CONTENT_GENERATED))
                    .then(persistenceService.getDocumentById(documentId))
                    .map(DocumentMapper::toStructureResponse)
                    .flatMap(fresh ->
                            recoverIncompleteSections(documentId, fresh, type, lang, attemptsLeft - 1)
                    );
        });
    }


    private Mono<Void> formattingPhase(Long documentId) {
        return persistenceService.updateStatus(documentId, DocumentStatus.FORMATTING)
                .then(formattingAdapter.formatAndSave(documentId))
                .then(persistenceService.updateStatus(documentId, DocumentStatus.FORMATTED))
                .doOnSuccess(v -> log.info("🪶 Document {} formatted successfully", documentId))
                .onErrorResume(e -> {
                    log.error("❌ Formatting failed for document {}: {}", documentId, e.getMessage());
                    return persistenceService.updateStatus(documentId, DocumentStatus.FORMATTING_FAILED);
                });
    }


    private Mono<Void> regenerateSection(Long documentId,
                                         SectionDto section,
                                         String lang,
                                         DocumentType type) {
        var typeConfig = properties.getTypes().get(type.name());
        var traceId = UUID.randomUUID().toString();

        return contentService.generateUntilEnough(
                        documentId,
                        section,
                        type,
                        lang,
                        typeConfig,
                        Math.max(1, Optional.ofNullable(typeConfig.getMaxIterations()).orElse(1)),
                        1,
                        traceId
                )
                .map(this::cleanupReferences)
                .flatMap(updated -> persistenceService.saveExpandedSection(documentId, updated))
                .doOnSuccess(v -> log.info("♻️ [{}] regenerateSection: saved '{}'", traceId, section.getTitle()))
                .onErrorResume(e -> {
                    log.error("❌ [{}] regenerateSection failed for '{}' (doc={}): {}", traceId, section.getTitle(), documentId, e.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    /**
     * Основной метод генерации секций документа.
     */
    private Flux<Void> generateSections(Long documentId, StructureResponse structure, DocumentType type, String lang) {
        List<SectionDto> allSections = structure.getChapters().stream()
                .flatMap(ch -> ch.getSections().stream())
                .collect(Collectors.toList());

        return Flux.fromIterable(allSections)
                .flatMap(section ->
                                contentService.generateSectionContent(documentId, section, type, lang)
                                        // 1. КЛЮЧЕВОЙ ШАГ: Очистка и переиндексация ссылок
                                        .map(this::cleanupReferences)
                                        // 2. Сохранение в БД
                                        .flatMap(sec -> persistenceService.saveExpandedSection(documentId, sec))
                                        .doOnSuccess(sec -> log.info("📌 Section '{}' saved for document {}", section.getTitle(), documentId))
                                        .onErrorResume(e -> {
                                            log.error("❌ Section '{}' failed: {}", section.getTitle(), e.getMessage());
                                            // Сохраняем последнее известное состояние (пустое)
                                            return persistenceService.saveExpandedSection(documentId, section).then();
                                        }),
                        MAX_PARALLEL_SECTIONS
                );
    }

    /**
     * Проверяет поле 'content' на наличие цитирований вида [N] или групп [N,M,K],
     * удаляет из массива 'references' те записи, на которые нет ссылок в тексте,
     * и выполняет переиндексацию оставшихся ссылок.
     *
     * @param section Объект секции, у которого уже сгенерированы content и references.
     * @return Обновленный объект секции с синхронизированными ссылками.
     */
    private SectionDto cleanupReferences(SectionDto section) {
        if (section.getContent() == null || section.getReferences() == null) {
            return section;
        }

        // Паттерн для поиска любых цитирований вида [N] или [N, M, K]
        Pattern citationPattern = Pattern.compile("\\[([\\d,\\s]+)\\]");

        // 1. Находим все использованные индексы цитирования [N] в тексте
        Set<Integer> citedIndices = new HashSet<>();
        Matcher discoverMatcher = citationPattern.matcher(section.getContent());

        while (discoverMatcher.find()) {
            String group = discoverMatcher.group(1); // например "1,2,3,4"
            for (String part : group.split(",")) {
                try {
                    int idx = Integer.parseInt(part.trim());
                    // Проверяем, что индекс валиден (больше 0) и находится в пределах оригинального списка
                    if (idx > 0 && idx <= section.getReferences().size()) {
                        citedIndices.add(idx);
                    }
                } catch (NumberFormatException ignored) {
                    // Игнорируем невалидные числа
                }
            }
        }

        // 2. Формируем новый список ссылок и карту переиндексации
        List<String> newReferences = new ArrayList<>();
        Map<Integer, Integer> oldToNew = new HashMap<>();
        int newIdx = 1;

        for (int i = 0; i < section.getReferences().size(); i++) {
            int oldIdx = i + 1;
            if (citedIndices.contains(oldIdx)) {
                newReferences.add(section.getReferences().get(i));
                oldToNew.put(oldIdx, newIdx++);
            }
        }

        // 3. Обновляем content: Переиндексация ссылок за один проход
        if (!oldToNew.isEmpty()) {
            String originalContent = section.getContent();
            Matcher replaceMatcher = citationPattern.matcher(originalContent);
            StringBuffer sb = new StringBuffer();

            while (replaceMatcher.find()) {
                String group = replaceMatcher.group(1);
                List<String> replaced = new ArrayList<>();

                for (String part : group.split(",")) {
                    try {
                        int oldIdx = Integer.parseInt(part.trim());
                        if (oldToNew.containsKey(oldIdx)) {
                            // Если старый индекс процитирован и сохранен, используем новый индекс
                            replaced.add(String.valueOf(oldToNew.get(oldIdx)));
                        }
                        // else: если индекс не содержится в карте (то есть он был удален/невалиден),
                        // мы его просто игнорируем, не добавляя в replaced.
                    } catch (NumberFormatException ignored) {
                        // Игнорируем невалидные части
                    }
                }

                String replacement;
                if (!replaced.isEmpty()) {
                    // Преобразуем строковые индексы в числа для сортировки
                    List<Integer> finalIndices = replaced.stream()
                            .map(Integer::parseInt)
                            .sorted()
                            .collect(Collectors.toList());

                    // Формируем новую строку цитирования [N,M,K]
                    replacement = "[" + finalIndices.stream()
                            .map(String::valueOf)
                            .collect(Collectors.joining(",")) + "]";
                } else {
                    // Если после фильтрации группа стала пустой (например, было [3,4], а [3] и [4] удалены),
                    // заменяем всю конструкцию на пустую строку.
                    replacement = "";
                }

                // Замена найденого паттерна
                replaceMatcher.appendReplacement(sb, replacement);
            }
            replaceMatcher.appendTail(sb);

            section.setContent(sb.toString().trim());
        }

        // 4. Устанавливаем обновлённый список ссылок
        section.setReferences(newReferences);

        return section;
    }



    private boolean isSectionFilled(SectionDto section, DocumentGenerationProperties.DocumentTypeConfig typeConfig) {
        if (section == null || section.getContent() == null) return false;

        int chars = section.getContent().length();
        int words = section.getContent().trim().split("\\s+").length;

        // ВАЖНО: Текущая проверка является чисто количественной.
        return (chars >= typeConfig.getMinCharsPerSection() || words >= typeConfig.getMinWordsPerSection());
    }


    private Mono<Void> handleFailure(Long documentId, Throwable e) {
        log.error("❌ Pipeline failed for document {}: {}", documentId, e.getMessage(), e);
        return persistenceService.updateStatus(documentId, DocumentStatus.FAILED)
                .doOnSuccess(ignored -> log.info("🔄 Updated status for document {} to FAILED", documentId))
                .onErrorResume(err -> {
                    log.error("⚠️ Cannot persist FAILED status for document {}: {}", documentId, err.getMessage());
                    return Mono.empty();
                });
    }
}
