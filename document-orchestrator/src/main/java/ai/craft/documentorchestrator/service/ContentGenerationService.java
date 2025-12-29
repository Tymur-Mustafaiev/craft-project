    package ai.craft.documentorchestrator.service;

    import ai.craft.documentorchestrator.client.ContentGenerationOrchestratorClient;
    import ai.craft.documentorchestrator.config.DocumentGenerationProperties;
    import ai.craft.documentorchestrator.dto.*;
    import ai.craft.documentorchestrator.enums.DocumentType;
    import ai.craft.documentorchestrator.exception.EmptyContentException;
    import ai.craft.documentorchestrator.util.DocumentMapper;
    import lombok.RequiredArgsConstructor;
    import lombok.extern.slf4j.Slf4j;
    import org.springframework.stereotype.Component;
    import org.springframework.web.reactive.function.client.WebClientResponseException;
    import reactor.core.publisher.Flux;
    import reactor.core.publisher.Mono;
    import reactor.core.scheduler.Schedulers;
    import reactor.util.retry.Retry;

    import java.time.Duration;
    import java.util.ArrayList;
    import java.util.List;
    import java.util.Optional;
    import java.util.UUID;
    import java.util.concurrent.TimeoutException;
    import java.util.stream.Collectors;
    import java.util.stream.Stream;

    @Component
    @RequiredArgsConstructor
    @Slf4j
    public class ContentGenerationService {

        private final ContentGenerationOrchestratorClient generationClient;
        private final DocumentGenerationProperties properties;
        private final PersistenceService persistenceService;

        private static final Duration CALL_TIMEOUT = Duration.ofMinutes(30);
        private static final Duration BASE_BACKOFF = Duration.ofSeconds(2);
        private static final int DEFAULT_MAX_ATTEMPTS = 3;
        private static final int MAX_PARALLELISM = 3;
        private static final int MAX_RECURSIVE_ATTEMPTS = 10;

        // ----------------- Public API -----------------

        public Mono<SectionDto> generateSectionContent(Long documentId,
                                                       SectionDto section,
                                                       DocumentType type,
                                                       String language) {
            if (documentId == null) return Mono.error(new IllegalArgumentException("documentId is null"));
            if (section == null) return Mono.error(new IllegalArgumentException("section is null"));
            if (type == null) return Mono.error(new IllegalArgumentException("document type is null"));

            DocumentGenerationProperties.DocumentTypeConfig typeConfig =
                    Optional.ofNullable(properties.getTypes().get(type.name()))
                            .orElseThrow(() -> new IllegalArgumentException("No config for document type: " + type));

            return processSection(documentId, section, type, language, typeConfig);
        }


        // ----------------- Internal Logic -----------------

        private Mono<SectionDto> processSection(Long documentId,
                                                SectionDto section,
                                                DocumentType type,
                                                String language,
                                                DocumentGenerationProperties.DocumentTypeConfig typeConfig) {

            int maxAttempts = Optional.ofNullable(typeConfig.getMaxIterations()).orElse(DEFAULT_MAX_ATTEMPTS);
            String traceId = UUID.randomUUID().toString().substring(0, 8);

            log.info("🧩 Start processing section '{}' (doc={}, trace={})", section.getTitle(), documentId, traceId);

            return generateUntilEnough(documentId, section, type, language, typeConfig, maxAttempts, 1, traceId)
                    .flatMap(finalSection ->
                            persistenceService.saveExpandedSection(documentId, finalSection)
                                    .thenReturn(finalSection)
                    )
                    .onErrorResume(e -> {
                        log.error("❌ Failed processing section '{}' for document {}: {}", section.getTitle(), documentId, e.getMessage(), e);

                        return persistenceService.saveExpandedSection(documentId, section)
                                .doOnSuccess(v -> log.info("⚠️ Saved partial content for section '{}' (doc={})", section.getTitle(), documentId))
                                .thenReturn(section);
                    });
        }

        public Mono<SectionDto> generateUntilEnough(Long documentId,
                                                    SectionDto section,
                                                    DocumentType type,
                                                    String language,
                                                    DocumentGenerationProperties.DocumentTypeConfig typeConfig,
                                                    int remainingAttempts,
                                                    int attempt,
                                                    String traceId) {

            if (remainingAttempts <= 0) {
                log.warn("⚠️ [{}] Section '{}' (doc={}) — no remaining attempts, returning last saved version.",
                        traceId, section.getTitle(), documentId);
                return saveSectionSafely(documentId, section);
            }

            if (attempt > MAX_RECURSIVE_ATTEMPTS) {
                log.error("❌ [{}] Too many recursive attempts (>{}) for section '{}' (doc={}), stopping generation.",
                        traceId, MAX_RECURSIVE_ATTEMPTS, section.getTitle(), documentId);
                return saveSectionSafely(documentId, section);
            }

            log.info("🌀 [{}] Attempt {} for section '{}' (doc={}) — remainingAttempts={}",
                    traceId, attempt, section.getTitle(), documentId, remainingAttempts);

            return generateBaseContent(documentId, section, type, language, typeConfig, attempt, traceId)
                    .flatMap(updated -> saveSectionSafely(documentId, updated))
                    .flatMap(updated -> {
                        if (isEnough(updated, typeConfig)) {
                            log.info("✅ [{}] Section '{}' (doc={}) reached sufficient content: {} chars",
                                    traceId, updated.getTitle(), documentId,
                                    updated.getContent() == null ? 0 : updated.getContent().length());
                            return Mono.just(updated);
                        }

                        log.warn("🔁 [{}] Section '{}' (doc={}) insufficient after generation ({} chars), retrying... (remainingAttempts={})",
                                traceId, updated.getTitle(), documentId,
                                updated.getContent() == null ? 0 : updated.getContent().length(),
                                remainingAttempts - 1);

                        // Успешная генерация, но недостаточный контент -> Рекурсивный вызов
                        return generateUntilEnough(documentId, updated, type, language, typeConfig,
                                remainingAttempts - 1, attempt + 1, traceId);
                    })
                    // КЛЮЧЕВОЕ ИЗМЕНЕНИЕ: Обработка ошибки
                    .onErrorResume(e -> {
                        log.error("❌ [{}] generateUntilEnough failed for section '{}' (doc={}): {}. Remaining attempts: {}",
                                traceId, section.getTitle(), documentId, e.getMessage(), remainingAttempts);

                        // Шаг 1: Находим и сохраняем последний актуальный или пустой DTO
                        return persistenceService.findSectionByDocumentIdAndTitle(documentId, section.getTitle())
                                .switchIfEmpty(Mono.just(section)) // Если в БД нет, берем текущий (пустой) DTO
                                .flatMap(lastSaved -> saveSectionSafely(documentId, lastSaved)) // Сохраняем последнее состояние
                                .flatMap(lastSaved -> {
                                    // Шаг 2: Проверяем оставшиеся попытки и решаем: повторять или сдаваться
                                    if (remainingAttempts > 1) {
                                        log.warn("🔄 [{}] Error occurred, retrying with remaining attempt #{} for section '{}'",
                                                traceId, remainingAttempts - 1, section.getTitle());

                                        // Рекурсивный вызов, используя последнюю сохраненную версию и уменьшая попытки
                                        return generateUntilEnough(documentId, lastSaved, type, language, typeConfig,
                                                remainingAttempts - 1, attempt + 1, traceId);
                                    } else {
                                        // Попыток не осталось
                                        log.error("⛔ [{}] Final attempt failed due to error, returning partial section '{}'.",
                                                traceId, section.getTitle());
                                        return Mono.just(lastSaved);
                                    }
                                });
                    });
        }

        private Mono<SectionDto> saveSectionSafely(Long documentId, SectionDto section) {
            return persistenceService.saveExpandedSection(documentId, section)
                    .doOnSuccess(saved ->
                            log.debug("💾 Section '{}' saved successfully (doc={}, {} chars)",
                                    section.getTitle(), documentId,
                                    section.getContent() == null ? 0 : section.getContent().length()))
                    .doOnError(e ->
                            log.error("❌ Failed to save section '{}' (doc={}): {}", section.getTitle(), documentId, e.getMessage()))
                    .thenReturn(section);
        }

        public boolean isEnough(SectionDto section, DocumentGenerationProperties.DocumentTypeConfig typeConfig) {
            if (section == null || section.getContent() == null) return false;

            int chars = section.getContent().length();
            int words = section.getContent().trim().isEmpty() ? 0 : section.getContent().trim().split("\\s+").length;

            boolean containsPlaceholder = section.getContent().contains("Добавь подробные") ||
                    section.getContent().contains("Дополнить автоматически");

            return (chars >= typeConfig.getMinCharsPerSection() || words >= typeConfig.getMinWordsPerSection())
                    && !containsPlaceholder;
        }


        private Mono<SectionDto> generateBaseContent(Long documentId,
                                                     SectionDto section,
                                                     DocumentType type,
                                                     String language,
                                                     DocumentGenerationProperties.DocumentTypeConfig typeConfig,
                                                     int attempt,
                                                     String traceId) {

            // 1. Сначала получаем Mono с тайтлом
            Mono<String> titleMono = persistenceService.getDocumentTitleById(documentId);

            // 2. Используем flatMap для работы с результатом (когда он будет готов)
            return titleMono.flatMap(documentTitle -> {


                // 3. Получаем базовый промпт из конфига
                String basePrompt = Optional.ofNullable(typeConfig.getPrompts().get(language))
                        .map(DocumentGenerationProperties.LanguagePrompts::getSection)
                        .orElse("");

                // 4. Форматируем content_hints в строку
                String hintsContext = "";
                // Проверяем, что хинты существуют и не пусты
                if (section.getContentHints() != null && !section.getContentHints().isEmpty()) {

                    // Выбираем заголовок для хинтов в зависимости от языка
                    String hintsLabel;
                    if ("RU".equalsIgnoreCase(language)) {
                        hintsLabel = "Ключевые подсказки для этого раздела (обязательно раскрой эти тезисы):";
                    } else if ("UA".equalsIgnoreCase(language)) {
                        hintsLabel = "Ключові підказки для цього розділу (обов'язково розкрий ці тези):";
                    } else { // Default to EN
                        hintsLabel = "Key hints for this section (you must expand on these points):";
                    }

                    // Превращаем список хинтов в строку с буллитами (•)
                    String formattedHints = section.getContentHints().stream()
                            .map(hint -> "• " + hint)
                            .collect(Collectors.joining("\n"));

                    hintsContext = hintsLabel + "\n" + formattedHints;
                }

                // 5. Объединяем базовый промпт и хинты в один 'контекст'
                // Используем Stream.of для элегантного соединения, пропуская пустые/null строки
                String finalContext = Stream.of(basePrompt, hintsContext)
                        .filter(s -> !s.isBlank())
                        .collect(Collectors.joining("\n\n")); // Разделяем двойным переносом строки для LLM

                // 6. Создаем запрос с ФИНАЛЬНЫМ контекстом
                SectionRequest req = new SectionRequest(documentTitle, section.getTitle(), finalContext);


                log.debug("⏳ [{}] generateBaseContent attempt={} section='{}' doc={} (words={}, chars={})",
                        traceId, attempt, section.getTitle(), documentId,
                        safeWordCount(section), safeLen(section));

                // 4. Вызываем генерацию, как и раньше
                return generationClient.generateSection(req, language, type)
                        .subscribeOn(Schedulers.boundedElastic())
                        .timeout(CALL_TIMEOUT)
                        .retryWhen(retrySpec())
                        .flatMap(res -> {
                            if (res == null || res.getContent() == null || res.getContent().isBlank()) {
                                log.warn("⚠️ [{}] Base generation returned empty for '{}' (doc={}, attempt={})",
                                        traceId, section.getTitle(), documentId, attempt);
                                return Mono.error(new IllegalStateException("External generation returned empty content"));
                            }

                            // Полностью обновляем контент
                            section.setContent(res.getContent().trim());

                            // Обновляем источники
                            if (res.getReferences() != null && !res.getReferences().isEmpty()) {
                                section.setReferences(res.getReferences());
                            } else {
                                section.setReferences(new ArrayList<>()); // очищаем, если пусто
                            }

                            return Mono.just(section);
                        })
                        .onErrorResume(e -> {
                            log.warn("❌ [{}] generateBaseContent failed for '{}' (doc={}, attempt={}): {}",
                                    traceId, section.getTitle(), documentId, attempt, e.getMessage());
                            return Mono.error(e);
                        });
            });
        }

        public Mono<Void> generateIntroductionAndConclusion(Long documentId,
                                                            DocumentType type,
                                                            String language) {
            if (documentId == null) return Mono.error(new IllegalArgumentException("documentId is null"));
            if (type == null) return Mono.error(new IllegalArgumentException("document type is null"));

            String traceId = UUID.randomUUID().toString().substring(0, 8);

            log.info("🔍 [{}] Starting intro/conclusion generation for doc={}, type={}, lang={}",
                    traceId, documentId, type, language);

            return persistenceService.getDocumentById(documentId)
                    .map(DocumentMapper::toStructureResponse)
                    .flatMap(structure -> {

                        if (structure == null) {
                            log.error("❌ [{}] Structure is null for document {}", traceId, documentId);
                            return Mono.error(new IllegalArgumentException("Document structure is null"));
                        }
                        if (structure.getTitle() == null || structure.getTitle().isBlank()) {
                            log.error("❌ [{}] Structure title is blank for document {}: {}", traceId, documentId, structure);
                            return Mono.error(new IllegalArgumentException("Document title is blank"));
                        }
                        if (structure.getChapters() == null) {
                            log.warn("⚠️ [{}] Structure chapters are null, normalizing to empty list for doc={}", traceId, documentId);
                            structure.setChapters(new ArrayList<>());
                        }
                        if (structure.getReferences() == null) {
                            log.warn("⚠️ [{}] Structure references are null, normalizing to empty list for doc={}", traceId, documentId);
                            structure.setReferences(new ArrayList<>());
                        }

                        log.info("🧠 [{}] Structure before sending to generation service: {}", traceId, structure);

                        // ----------------- CREATE MINIMAL DTO FOR GENERATION -----------------
                        StructureForGenerationRequest minimalDto = StructureForGenerationRequest.builder()
                                .title(structure.getTitle())
                                .chapters(structure.getChapters().stream()
                                        .map(chapterDto -> new StructureForGenerationRequest.ChapterItem(
                                                chapterDto.getTitle(),
                                                chapterDto.getSections() != null
                                                        ? chapterDto.getSections().stream()
                                                        .map(sec -> new StructureForGenerationRequest.SectionItem(sec.getTitle()))
                                                        .toList()
                                                        : List.of()
                                        ))
                                        .toList()
                                )
                                .build();


                        return generationClient.generateIntroAndConclusion(minimalDto, language, type)
                                .timeout(CALL_TIMEOUT)
                                .retryWhen(retrySpec())
                                .flatMap(updated -> {
                                    log.info("✍️ [{}] Generated intro/conclusion: intro='{}', conclusion='{}'",
                                            traceId, updated.introduction(), updated.conclusion());
                                    return persistenceService.saveIntroductionAndConclusion(documentId,
                                            updated.introduction(), updated.conclusion());
                                })
                                .doOnSuccess(v -> log.info("✅ [{}] Intro & conclusion successfully saved for doc={}", traceId, documentId))
                                .doOnError(e -> {
                                    if (e instanceof WebClientResponseException webEx) {
                                        log.error("❌ [{}] WebClient error: status={}, body={}", traceId, webEx.getStatusCode(), webEx.getResponseBodyAsString(), e);
                                    } else {
                                        log.error("❌ [{}] Failed to generate intro/conclusion for doc={}: {}", traceId, documentId, e.getMessage(), e);
                                    }
                                });
                    })
                    .onErrorResume(e -> {
                        log.error("⚠️ [{}] Error during intro/conclusion generation for doc={}: {}", traceId, documentId, e.getMessage(), e);
                        return Mono.empty();
                    });
        }

        public Mono<Void> generateAllChaptersContent(Long documentId,
                                                     DocumentType type,
                                                     String language) {
            if (documentId == null)
                return Mono.error(new IllegalArgumentException("documentId is null"));
            if (type == null)
                return Mono.error(new IllegalArgumentException("document type is null"));
            if (language == null || language.isBlank())
                return Mono.error(new IllegalArgumentException("language is null or blank"));

            String traceId = UUID.randomUUID().toString().substring(0, 8);
            log.info("📚 [{}] Starting chapter-by-chapter generation for doc={}, type={}, lang={}",
                    traceId, documentId, type, language);

            return persistenceService.getDocumentById(documentId)
                    .map(DocumentMapper::toStructureResponse)
                    .flatMapMany(structure -> {
                        if (structure == null) {
                            return Flux.error(
                                    new IllegalArgumentException("Document structure is null"));
                        }

                        var chapters = structure.getChapters() == null
                                ? List.<ChapterDto>of()
                                : structure.getChapters();

                        if (chapters.isEmpty()) {
                            log.warn("⚠️ [{}] No chapters found for document {}", traceId, documentId);
                            return Flux.empty();
                        }

                        String topicTitle = structure.getTitle() == null ? "Untitled Document" : structure.getTitle();

                        // Преобразуем главы в запросы для генератора
                        return Flux.fromIterable(chapters)
                                .map(ch -> {
                                    List<SectionTitleDto> sectionTitles =
                                            ch.getSections() == null
                                                    ? List.of()
                                                    : ch.getSections().stream()
                                                    .map(sec -> new SectionTitleDto(sec.getTitle()))
                                                    .toList();

                                    return new ChapterContentRequest(
                                            topicTitle,
                                            ch.getTitle(),
                                            sectionTitles
                                    );
                                });
                    })
                    .flatMap((ChapterContentRequest req) -> {
                                log.info("🧭 [{}] Generating chapter '{}' for topic '{}' (doc={}) — sectionsCount={}",
                                        traceId, req.title(), req.topicTitle(), documentId,
                                        req.sections() == null ? 0 : req.sections().size());

                                return generationClient.generateChapterContent(req, language, type)
                                        .timeout(CALL_TIMEOUT)
                                        .retryWhen(retrySpec())
                                        .flatMap(resp -> {
                                            if (resp == null || resp.getContent() == null || resp.getContent().isBlank()) {
                                                log.warn("⚠️ [{}] Empty content returned for chapter '{}' (doc={})",
                                                        traceId, req.title(), documentId);
                                                return Mono.error(new IllegalStateException("Empty chapter content for: " + req.title()));
                                            }

                                            log.info("✅ [{}] Generated chapter '{}' (doc={}), content length={}",
                                                    traceId, resp.getTitle(), documentId,
                                                    resp.getContent().length());

                                            return persistenceService.saveGeneratedChapterContent(
                                                    documentId,
                                                    resp.getTitle(),
                                                    resp.getContent(),
                                                    resp.getConclusion()
                                            );
                                        })
                                        .doOnSuccess(v -> log.info("💾 [{}] Saved generated chapter '{}' for doc={}",
                                                traceId, req.title(), documentId))
                                        .doOnError(e -> {
                                            if (e instanceof WebClientResponseException webEx) {
                                                log.error("❌ [{}] WebClient error generating chapter '{}': status={}, body={}",
                                                        traceId, req.title(), webEx.getStatusCode(), webEx.getResponseBodyAsString(), e);
                                            } else {
                                                log.error("❌ [{}] Error generating chapter '{}' (doc={}): {}",
                                                        traceId, req.title(), documentId, e.getMessage(), e);
                                            }
                                        });
                            },
                            MAX_PARALLELISM
                    )
                    .then()
                    .doOnSuccess(v -> log.info("🎯 [{}] All chapter generation tasks finished for doc={}", traceId, documentId))
                    .onErrorResume(e -> {
                        log.error("⚠️ [{}] Error during chapters generation for doc={}: {}", traceId, documentId, e.getMessage(), e);
                        return Mono.empty();
                    });
        }



        private int safeLen(SectionDto s) {
            return Optional.ofNullable(s).map(SectionDto::getContent).map(String::length).orElse(0);
        }

        private int safeWordCount(SectionDto s) {
            return Optional.ofNullable(s).map(SectionDto::getContent).map(this::wordCount).orElse(0);
        }

        private int wordCount(String text) {
            if (text == null || text.isBlank()) return 0;
            return text.trim().split("\\s+").length;
        }

        private static Retry retrySpec() {
            int maxRetries = 2;
            return Retry.backoff(maxRetries, BASE_BACKOFF)
                    .jitter(0.25d)
                    .maxBackoff(Duration.ofSeconds(20))
                    .filter(throwable -> {
                        if (throwable instanceof WebClientResponseException ex) {
                            int code = ex.getStatusCode().value();
                            return code == 429 || (code >= 500 && code < 600);
                        }
                        if (throwable instanceof TimeoutException) return false;
                        if (throwable instanceof java.io.IOException) return true;
                        String msg = throwable.getMessage() != null ? throwable.getMessage().toLowerCase() : "";
                        return msg.contains("temporarily") || msg.contains("rate") || msg.contains("overloaded") || msg.contains("503");
                    })
                    .doBeforeRetry(signal -> log.warn("🔁 Retry attempt {}/{} due to {}: {}",
                            signal.totalRetriesInARow() + 1,
                            maxRetries,
                            signal.failure().getClass().getSimpleName(),
                            signal.failure().getMessage()));
        }

        public static List<String> parseReferences(String text) {
            if (text == null || text.isBlank()) return new ArrayList<>();
            List<String> refs = new ArrayList<>();
            for (String line : text.split("\\r?\\n")) {
                if (!line.isBlank()) refs.add(line.trim());
            }
            return refs;
        }
    }
