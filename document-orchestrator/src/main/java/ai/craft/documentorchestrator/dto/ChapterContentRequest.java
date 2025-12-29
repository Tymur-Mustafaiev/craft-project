package ai.craft.documentorchestrator.dto;

import java.util.List;

public record ChapterContentRequest(
        String topicTitle,
        String title,
        List<SectionTitleDto> sections
) {}

