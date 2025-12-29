package ai.craft.documentorchestrator.service.strategy.impl;

import ai.craft.documentorchestrator.config.DocumentGenerationProperties;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.service.LanguageDetectionService;
import ai.craft.documentorchestrator.service.strategy.DocumentGenerationStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class GenericDocumentGenerationStrategy implements DocumentGenerationStrategy {

    private final DocumentGenerationProperties properties;
    private final LanguageDetectionService languageDetector;

    @Override
    public Mono<StructureResponse> generate(StructureResponse base,  DocumentType documentType) {
        DocumentGenerationProperties.DocumentTypeConfig config = properties.getTypes().get(documentType.name());

        if (config == null) {
            log.warn("No config found for type '{}', using default", documentType.name());
            return Mono.just(base);
        }

        String lang = languageDetector.detectLanguage(base.getTitle()); // ru, uk, en
        DocumentGenerationProperties.LanguagePrompts prompts = config.getPrompts().getOrDefault(lang, config.getPrompts().get("ru"));

        log.info("📝 Generating {} ({}) in language '{}'", documentType.name(), config.getDescription(), lang);

        if (config.isFlattenChapters()) {
            base.setChapters(Collections.emptyList());
            base.setIntroduction(prompts.getIntroduction().replace("{title}", base.getTitle()));
            base.setConclusion(prompts.getConclusion());
        } else {
            base.getChapters().forEach(ch -> ch.getSections().forEach(sec -> {
                if (prompts.getSection() != null && !prompts.getSection().isBlank()) {
                    sec.setContent(Optional.ofNullable(sec.getContent()).orElse(""));
                }
            }));
            base.setIntroduction(prompts.getIntroduction());
            base.setConclusion(prompts.getConclusion());
        }

        return Mono.just(base);
    }
}

