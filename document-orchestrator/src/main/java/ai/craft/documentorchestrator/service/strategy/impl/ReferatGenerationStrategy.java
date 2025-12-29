package ai.craft.documentorchestrator.service.strategy.impl;

import ai.craft.documentorchestrator.config.DocumentGenerationProperties;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.service.LanguageDetectionService;
import ai.craft.documentorchestrator.service.strategy.AbstractDocumentGenerationStrategy;
import ai.craft.documentorchestrator.service.strategy.DocumentGenerationStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Slf4j
@Component("REFERAT")
@RequiredArgsConstructor
public class ReferatGenerationStrategy extends AbstractDocumentGenerationStrategy {

    @Override
    public Mono<StructureResponse> generate(StructureResponse base, DocumentType documentType) {
        appendToSections(base);

        log.info("📗 Generating referat (10–15 pages)");
        return Mono.just(base);
    }
}

