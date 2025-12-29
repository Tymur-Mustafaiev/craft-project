package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.client.ContentGenerationOrchestratorClient;
import ai.craft.documentorchestrator.dto.GeneratedDocumentResult;
import ai.craft.documentorchestrator.dto.StructureRequest;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.entity.*;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class StructureGenerationService {

    private final ContentGenerationOrchestratorClient orchestratorClient;
    private final SubscriptionService subscriptionService;
    private final UserService userService;
    private final DocumentRepository documentRepository;
    private final LanguageDetectionService languageDetectionService;

    private static final Retry RETRY = Retry.fixedDelay(3, Duration.ofSeconds(1));

    /**
     * Generates structure, checks document generation limit,
     * consumes limit, saves document to DB, returns document id + generated structure.
     */
    @Transactional
    public Mono<GeneratedDocumentResult> generateAndSaveStructure(Long userId, String prompt, DocumentType type) {
        log.info("Starting structure generation for userId={}, type={} ...", userId, type);

        return subscriptionService.getDocumentGenerationLimit(userId)
                .flatMap(limitDto -> {
                    if (limitDto.getDocumentGen() <= 0) {
                        return Mono.error(new RuntimeException(
                                "Document generation limit exceeded for user " + userId
                        ));
                    }

                    return subscriptionService.consumeDocumentGeneration(userId)
                            .then(generateStructureWithRetry(prompt, type))
                            .flatMap(structure ->
                                    userService.getUserByIdMono(userId)
                                            .flatMap(user -> saveStructureToDB(user, prompt, type, structure)
                                                    .map(savedId -> new GeneratedDocumentResult(savedId, structure))
                                            )
                            );
                });
    }

    /**
     * Regenerates structure, checks structure regeneration limit,
     * consumes limit, updates document in DB, returns updated document.
     */
    @Transactional
    public Mono<GeneratedDocumentResult> regenerateStructure(Long documentId, String prompt) {
        log.info("Regeneration request for documentId={} ...", documentId);

        return Mono.fromCallable(() -> documentRepository.findWithAllRelations(documentId)
                        .orElseThrow(() -> new RuntimeException("Document not found: " + documentId)))
                .flatMap(document -> {
                    Long userId = document.getUser().getId();

                    return subscriptionService.getStructureRegenerationLimit(userId)
                            .flatMap(limitDto -> {
                                if (limitDto.getStructureRegen() <= 0) {
                                    return Mono.error(new RuntimeException(
                                            "Structure regeneration limit exceeded for user " + userId
                                    ));
                                }

                                return subscriptionService.consumeStructureRegeneration(userId)
                                        .then(generateStructureWithRetry(prompt, document.getType()))
                                        .flatMap(structure -> persistStructure(document, structure)
                                                .thenReturn(new GeneratedDocumentResult(document.getId(), structure))
                                        );
                            });
                });
    }

    /**
     * Calls orchestratorClient.generateStructure with retry
     */
    private Mono<StructureResponse> generateStructureWithRetry(String prompt, DocumentType type) {
        return Mono.fromCallable(() -> languageDetectionService.detectLanguage(prompt))
                .flatMap(lang ->
                        orchestratorClient.generateStructure(new StructureRequest(prompt), lang, type)
                                .retryWhen(RETRY)
                                .doOnSubscribe(sub -> log.info("🌍 Language detected = '{}', type={}", lang, type))
                )
                .onErrorMap(e -> new RuntimeException("Failed to generate structure from orchestrator", e));
    }


    /**
     * Saves generated structure into database
     */
    private Mono<Long> saveStructureToDB(UserEntity user, String prompt, DocumentType type, StructureResponse structure) {
        return Mono.fromCallable(() -> {
            DocumentEntity document = DocumentEntity.builder()
                    .user(user)
                    .topic(structure.getTitle() != null ? structure.getTitle() : prompt)
                    .type(type)
                    .status(DocumentStatus.STRUCTURE_GENERATED)
                    .introduction(structure.getIntroduction())
                    .conclusion(structure.getConclusion())
                    .build();

            populateChapters(document, structure);

            documentRepository.save(document);
            log.info("Document saved with id={}", document.getId());
            return document.getId();
        });
    }

    /** * Updates existing document with regenerated structure */
    public Mono<Void> persistStructure(DocumentEntity document, StructureResponse structure) {
        return Mono.fromRunnable(() -> {
            document.setTopic(structure.getTitle() != null ? structure.getTitle() : document.getTopic());
            document.setIntroduction(structure.getIntroduction());
            document.setConclusion(structure.getConclusion());
            document.setStatus(DocumentStatus.STRUCTURE_GENERATED);
            document.getChapters().clear();
            populateChapters(document, structure);
            documentRepository.save(document);
            log.info("Document regenerated with id={}", document.getId());
        });
    }

    @Transactional
    public Mono<StructureResponse> persistStructure(Long documentId, StructureResponse structure, DocumentStatus status) {
        return Mono.fromCallable(() -> {
            // Загружаем документ с полной структурой
            DocumentEntity document = documentRepository.findWithAllRelations(documentId)
                    .orElseThrow(() -> new RuntimeException("Document not found: " + documentId));

            // Обновляем заголовок, introduction, conclusion и статус
            if (structure.getTitle() != null && !structure.getTitle().isBlank()) {
                document.setTopic(structure.getTitle());
            }
            if (structure.getIntroduction() != null) {
                document.setIntroduction(structure.getIntroduction());
            }
            if (structure.getConclusion() != null) {
                document.setConclusion(structure.getConclusion());
            }
            document.setStatus(status);

            // Обновляем главы и секции
            if (structure.getChapters() != null) {
                var existingChaptersMap = document.getChapters().stream()
                        .filter(c -> c.getOrd() != null)
                        .collect(Collectors.toMap(ChapterEntity::getOrd, c -> c));

                List<ChapterEntity> updatedChapters = IntStream.range(0, structure.getChapters().size())
                        .mapToObj(chapIndex -> {
                            var chDto = structure.getChapters().get(chapIndex);

                            ChapterEntity chapter = existingChaptersMap.getOrDefault(chapIndex,
                                    ChapterEntity.builder()
                                            .document(document)
                                            .sections(new ArrayList<>())
                                            .ord(chapIndex)
                                            .build());

                            chapter.setTitle(chDto.getTitle());
                            if (chDto.getContent() != null && !chDto.getContent().isBlank()) {
                                chapter.setContent(chDto.getContent());
                            }
                            if (chDto.getConclusion() != null && !chDto.getConclusion().isBlank()) {
                                chapter.setConclusion(chDto.getConclusion());
                            }

                            // Обновляем секции
                            var existingSectionsMap = chapter.getSections().stream()
                                    .filter(s -> s.getOrd() != null)
                                    .collect(Collectors.toMap(SectionEntity::getOrd, s -> s));

                            List<SectionEntity> updatedSections = IntStream.range(0, chDto.getSections() != null ? chDto.getSections().size() : 0)
                                    .mapToObj(secIndex -> {
                                        var sDto = chDto.getSections().get(secIndex);

                                        SectionEntity section = existingSectionsMap.getOrDefault(secIndex,
                                                SectionEntity.builder()
                                                        .chapter(chapter)
                                                        .ord(secIndex)
                                                        .build());

                                        section.setTitle(sDto.getTitle());
                                        if (sDto.getContent() != null && !sDto.getContent().isBlank()) {
                                            section.setContent(sDto.getContent());
                                        }

                                        // Обновляем contentHints
                                        section.setContentHints(Optional.ofNullable(section.getContentHints())
                                                .orElse(new ArrayList<>()));
                                        section.getContentHints().clear();
                                        if (sDto.getContentHints() != null) {
                                            section.getContentHints().addAll(sDto.getContentHints().stream()
                                                    .map(hint -> SectionContentHintEntity.builder()
                                                            .hint(hint)
                                                            .section(section)
                                                            .build())
                                                    .toList());
                                        }

                                        // Обновляем references
                                        section.setReferences(Optional.ofNullable(section.getReferences())
                                                .orElse(new ArrayList<>()));
                                        section.getReferences().clear();
                                        if (sDto.getReferences() != null) {
                                            section.getReferences().addAll(sDto.getReferences().stream()
                                                    .map(ref -> SectionReferenceEntity.builder()
                                                            .reference(ref)
                                                            .section(section)
                                                            .build())
                                                    .toList());
                                        }

                                        return section;
                                    }).collect(Collectors.toCollection(ArrayList::new));

                            chapter.getSections().clear();
                            chapter.getSections().addAll(updatedSections);

                            return chapter;
                        }).collect(Collectors.toCollection(ArrayList::new));

                document.getChapters().clear();
                document.getChapters().addAll(updatedChapters);
            }

            documentRepository.save(document);
            log.info("📌 Document {} persisted successfully with status {} and {} chapters",
                    documentId, status, document.getChapters().size());

            return structure;
        }).subscribeOn(Schedulers.boundedElastic());
    }


    /**
     * Helper method to populate chapters, sections, hints, and references
     */
    private void populateChapters(DocumentEntity document, StructureResponse structure) {
        int chapterOrd = 0;
        for (var chapterDto : structure.getChapters()) {
            ChapterEntity chapter = ChapterEntity.builder()
                    .ord(chapterOrd++)
                    .title(chapterDto.getTitle())
                    .content(chapterDto.getContent())
                    .conclusion(chapterDto.getConclusion())
                    .document(document)
                    .build();

            int sectionOrd = 0;
            for (var sectionDto : chapterDto.getSections()) {
                SectionEntity section = SectionEntity.builder()
                        .ord(sectionOrd++)
                        .title(sectionDto.getTitle())
                        .content(sectionDto.getContent())
                        .chapter(chapter)
                        .build();

                for (String hint : sectionDto.getContentHints()) {
                    section.getContentHints().add(
                            SectionContentHintEntity.builder()
                                    .hint(hint)
                                    .section(section)
                                    .build()
                    );
                }

                for (String ref : sectionDto.getReferences()) {
                    section.getReferences().add(
                            SectionReferenceEntity.builder()
                                    .reference(ref)
                                    .section(section)
                                    .build()
                    );
                }

                chapter.getSections().add(section);
            }

            document.getChapters().add(chapter);
        }
    }
}
