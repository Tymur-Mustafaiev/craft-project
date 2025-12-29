package ai.craft.documentorchestrator.service.strategy.impl;

import ai.craft.documentorchestrator.config.DocumentGenerationProperties;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.service.LanguageDetectionService;
import ai.craft.documentorchestrator.service.strategy.AbstractDocumentGenerationStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Slf4j
@Component("COURSEWORK")
@RequiredArgsConstructor
public class CourseworkGenerationStrategy extends AbstractDocumentGenerationStrategy {

    private final DocumentGenerationProperties properties;
    private final LanguageDetectionService languageDetector;

    @Override
    public Mono<StructureResponse> generate(StructureResponse base, DocumentType documentType) {
        String lang = languageDetector.detectLanguage(base.getTitle());
        DocumentGenerationProperties.DocumentTypeConfig config = properties.getTypes().getOrDefault(documentType.name(), null);

        if (config == null) {
            log.warn("No config found for '{}', using default", documentType.name());
            appendToSections(base);
            return Mono.just(base);
        }

        var prompts = config.getPrompts().getOrDefault(lang, config.getPrompts().get("ru"));
        if (prompts == null) {
            log.warn("No prompts found for language '{}', using default", lang);
            appendToSections(base);
        } else {
            appendToSections(base);
            setIntroAndConclusion(base,
                    prompts.getIntroduction().replace("{title}", base.getTitle()),
                    prompts.getConclusion()
            );
        }

        log.info("🎓 Generating extended coursework (25–35 pages) in language '{}'", lang);
        return Mono.just(base);
    }
}
