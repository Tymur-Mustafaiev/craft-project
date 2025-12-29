package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.dto.SectionDto;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.entity.DocumentEntity;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.config.DocumentGenerationProperties;
import ai.craft.documentorchestrator.service.security.TokenService;
import ai.craft.documentorchestrator.util.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentRecoveryService {

    private final PersistenceService persistenceService;
    private final ContentGenerationService contentService;
    private final FormattingServiceAdapter formattingAdapter;
    private final DocumentGenerationProperties properties;
    private final LanguageDetectionService languageDetectionService;
    private final StructureGenerationService  structureGenerationService;

    private static final int MAX_PARALLEL_SECTIONS = 3;
    private static final int MAX_RECOVERY_ATTEMPTS = 3;

    /**
     * Восстанавливает документ с проверкой прав пользователя
     */
    public Mono<Void> recoverDocument(Long documentId, Long currentUserId) {
        return persistenceService.getDocumentById(documentId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found: " + documentId)))
                .flatMap(doc -> {
                    if (!doc.getUser().getId().equals(currentUserId)) {
                        return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to recover this document"));
                    }
                    return recoverDocumentInternal(doc);
                });
    }

    /**
     * Внутренний метод восстановления документа (без проверки прав)
     */
    private Mono<Void> recoverDocumentInternal(DocumentEntity doc) {
        Long documentId = doc.getId();
        DocumentType type = doc.getType();
        StructureResponse structure = DocumentMapper.toStructureResponse(doc);
        String lang = languageDetectionService.detectLanguage(structure.getTitle());
        var typeConfig = properties.getTypes().get(type.name());

        return persistenceService.updateStatus(documentId, DocumentStatus.RECOVERING)
                .then(recoverIncompleteSectionsLoop(documentId, structure, type, lang, MAX_RECOVERY_ATTEMPTS))
                .then(persistenceService.getDocumentById(documentId))
                .map(DocumentMapper::toStructureResponse)
                .flatMap(finalStructure -> {
                    List<SectionDto> remainingIncomplete = finalStructure.getChapters().stream()
                            .flatMap(ch -> ch.getSections().stream())
                            .filter(sec -> !isSectionFilled(sec, typeConfig))
                            .toList();

                    DocumentStatus finalContentStatus = remainingIncomplete.isEmpty()
                            ? DocumentStatus.RECOVERED
                            : DocumentStatus.CONTENT_PARTIALLY_GENERATED;

                    return structureGenerationService.persistStructure(documentId, finalStructure, finalContentStatus)
                            .doOnSuccess(v -> {
                                if (!remainingIncomplete.isEmpty()) {
                                    log.warn("⚠️ Document {} remains partially incomplete after recovery. Remaining sections: {}", documentId, remainingIncomplete.size());
                                }
                            });
                })
                .then(formattingPhase(documentId))
                .then(persistenceService.updateStatus(documentId, DocumentStatus.COMPLETED))
                .doOnSuccess(v -> log.info("🪶 Document {} successfully recovered and marked COMPLETED", documentId))
                .onErrorResume(e -> {
                    log.error("❌ Recovery failed for document {}: {}", documentId, e.getMessage());
                    return persistenceService.updateStatus(documentId, DocumentStatus.RECOVERY_FAILED)
                            .then(Mono.error(e));
                });
    }

    private Mono<Void> recoverIncompleteSectionsLoop(Long documentId,
                                                     StructureResponse structure,
                                                     DocumentType type,
                                                     String lang,
                                                     int attemptsLeft) {
        return Mono.defer(() -> {
            var typeConfig = properties.getTypes().get(type.name());
            List<SectionDto> incomplete = structure.getChapters().stream()
                    .flatMap(ch -> ch.getSections().stream())
                    .filter(sec -> !isSectionFilled(sec, typeConfig))
                    .toList();

            if (incomplete.isEmpty()) {
                log.info("✅ Recovery loop completed for document {}: all sections are filled.", documentId);
                return Mono.empty();
            }

            if (attemptsLeft <= 0) {
                log.error("⛔ Recovery attempts exhausted for document {}. Remaining incomplete sections: {}",
                        documentId, incomplete.size());
                return persistenceService.updateStatus(documentId, DocumentStatus.CONTENT_RECOVERY_FAILED)
                        .then(Mono.empty());
            }

            log.warn("⚠️ Document {} has {} incomplete sections. Starting recovery attempt #{}...",
                    documentId, incomplete.size(), MAX_RECOVERY_ATTEMPTS - attemptsLeft + 1);

            return Flux.fromIterable(incomplete)
                    .flatMap(section -> robustRegenerateSection(documentId, section, lang, type), MAX_PARALLEL_SECTIONS)
                    .then()
                    .then(persistenceService.getDocumentById(documentId))
                    .map(DocumentMapper::toStructureResponse)
                    .flatMap(freshStructure ->
                            recoverIncompleteSectionsLoop(documentId, freshStructure, type, lang, attemptsLeft - 1)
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
                    return persistenceService.updateStatus(documentId, DocumentStatus.FORMATTING_FAILED)
                            .then(Mono.error(e));
                });
    }

    private Mono<Void> robustRegenerateSection(Long documentId,
                                               SectionDto section,
                                               String lang,
                                               DocumentType type) {
        var typeConfig = properties.getTypes().get(type.name());
        String traceId = UUID.randomUUID().toString().substring(0, 8);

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
                .doOnSuccess(v -> log.info("♻️ [{}] Section recovered: '{}'", traceId, section.getTitle()))
                .onErrorResume(e -> {
                    log.error("❌ [{}] Failed to recover section '{}' (doc={}): {}", traceId, section.getTitle(), documentId, e.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    private SectionDto cleanupReferences(SectionDto section) {
        if (section.getContent() == null || section.getReferences() == null) {
            return section;
        }

        Pattern citationPattern = Pattern.compile("\\[([\\d,\\s]+)\\]");
        Set<Integer> citedIndices = new HashSet<>();
        Matcher discoverMatcher = citationPattern.matcher(section.getContent());

        while (discoverMatcher.find()) {
            String group = discoverMatcher.group(1);
            for (String part : group.split(",")) {
                try {
                    int idx = Integer.parseInt(part.trim());
                    if (idx > 0 && idx <= section.getReferences().size()) {
                        citedIndices.add(idx);
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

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
                            replaced.add(String.valueOf(oldToNew.get(oldIdx)));
                        }
                    } catch (NumberFormatException ignored) {}
                }

                String replacement;
                if (!replaced.isEmpty()) {
                    List<Integer> finalIndices = replaced.stream()
                            .map(Integer::parseInt)
                            .sorted()
                            .toList();
                    replacement = "[" + finalIndices.stream().map(String::valueOf).collect(Collectors.joining(",")) + "]";
                } else {
                    replacement = "";
                }
                replaceMatcher.appendReplacement(sb, replacement);
            }
            replaceMatcher.appendTail(sb);
            section.setContent(sb.toString().trim());
        }

        section.setReferences(newReferences);
        return section;
    }

    private boolean isSectionFilled(SectionDto section, DocumentGenerationProperties.DocumentTypeConfig typeConfig) {
        if (section == null || section.getContent() == null) return false;
        int chars = section.getContent().length();
        int words = section.getContent().trim().split("\\s+").length;
        return (chars >= typeConfig.getMinCharsPerSection() || words >= typeConfig.getMinWordsPerSection());
    }
}
