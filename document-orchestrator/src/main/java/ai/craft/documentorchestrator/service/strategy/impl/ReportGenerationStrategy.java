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
@Component("REPORT")
@RequiredArgsConstructor
public class ReportGenerationStrategy extends AbstractDocumentGenerationStrategy {

    @Override
    public Mono<StructureResponse> generate(StructureResponse base, DocumentType documentType) {
        appendToSections(base);


        log.info("📘 Generating report (10–15 pages)");
        return Mono.just(base);
    }
}


