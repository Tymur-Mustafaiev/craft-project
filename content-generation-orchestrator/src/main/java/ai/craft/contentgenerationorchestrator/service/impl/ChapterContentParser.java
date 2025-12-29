package ai.craft.contentgenerationorchestrator.service.impl;

import ai.craft.contentgenerationorchestrator.dto.ChapterContentResponse;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.service.ContentParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class ChapterContentParser implements ContentParser<ChapterContentResponse> {

    private static final ObjectMapper mapper = new ObjectMapper();

    @Override
    public ChapterContentResponse parse(String raw, DocumentType type) {
        try {
            String cleaned = raw
                    .replaceAll("```json", "")
                    .replaceAll("```", "")
                    .trim();

            ChapterContentResponse response = mapper.readValue(cleaned, ChapterContentResponse.class);

            if (response.getContent() == null || response.getConclusion() == null) {
                log.warn("⚠️ Incomplete chapter content for type {}: {}", type, cleaned);
            }

            return response;
        } catch (Exception e) {
            log.error("❌ Failed to parse chapter content for {}: {}", type, e.getMessage());
            throw new RuntimeException("Failed to parse ChapterContentResponse", e);
        }
    }
}
