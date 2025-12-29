package ai.craft.documentorchestrator.service.strategy;

import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.enums.DocumentType;
import reactor.core.publisher.Mono;

public interface DocumentGenerationStrategy {
    Mono<StructureResponse> generate(StructureResponse baseStructure, DocumentType documentType);
}
