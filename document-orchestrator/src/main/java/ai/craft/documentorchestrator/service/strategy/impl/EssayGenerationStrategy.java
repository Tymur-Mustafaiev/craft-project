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
@Component("ESSAY")
@RequiredArgsConstructor
public class EssayGenerationStrategy extends AbstractDocumentGenerationStrategy {

    private final DocumentGenerationProperties properties;
    private final LanguageDetectionService languageDetector;

    @Override
    public Mono<StructureResponse> generate(StructureResponse base, DocumentType documentType) {
        String lang = languageDetector.detectLanguage(base.getTitle());
        DocumentGenerationProperties.DocumentTypeConfig config = properties.getTypes().getOrDefault(documentType.name(), null);

        clearChapters(base);

        if (config != null) {
            var prompts = config.getPrompts().getOrDefault(lang, config.getPrompts().get("ru"));
            if (prompts != null) {
                setIntroAndConclusion(base,
                        prompts.getIntroduction().replace("{title}", base.getTitle()),
                        prompts.getConclusion()
                );
            } else {
                setIntroAndConclusion(base, "Напиши эссе на тему: " + base.getTitle(), "Сделай вывод по теме эссе.");
                log.warn("No prompts found for ESSAY in '{}', using defaults", lang);
            }
        } else {
            setIntroAndConclusion(base, "Напиши эссе на тему: " + base.getTitle(), "Сделай вывод по теме эссе.");
            log.warn("No config found for ESSAY, using defaults");
        }

        log.info("📝 Generating essay (~300 words) in language '{}'", lang);
        return Mono.just(base);
    }
}


