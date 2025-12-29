package ai.craft.documentorchestrator.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record StructureForGenerationRequest(
        String title,
        List<ChapterItem> chapters
) {
    public record ChapterItem(
            String title,
            List<SectionItem> sections
    ) {}

    public record SectionItem(
            String title
    ) {}
}