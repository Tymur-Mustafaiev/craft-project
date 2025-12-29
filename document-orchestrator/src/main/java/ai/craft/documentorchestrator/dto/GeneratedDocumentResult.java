package ai.craft.documentorchestrator.dto;

import lombok.Builder;

@Builder
public record GeneratedDocumentResult(
        Long documentId,
        StructureResponse structure
) { }
