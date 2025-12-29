package ai.craft.contentgenerationorchestrator.dto;

import java.util.List;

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