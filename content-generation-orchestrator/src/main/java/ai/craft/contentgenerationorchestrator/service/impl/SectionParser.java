package ai.craft.contentgenerationorchestrator.service.impl;

import ai.craft.contentgenerationorchestrator.dto.SectionResponse;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.service.ContentParser;
import ai.craft.contentgenerationorchestrator.util.JsonExtractor;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class SectionParser implements ContentParser<SectionResponse> {

    @Override
    public SectionResponse parse(String raw, DocumentType type) {
        try {
            JsonNode node = JsonExtractor.extractAndFixJson(raw);

            String title = node.has("title") ? node.get("title").asText() : "";
            String content = node.has("content") ? node.get("content").asText() : "";
//            log.info(raw);
            // Извлечение источников
            List<String> references = new ArrayList<>();
            if (node.has("references") && node.get("references").isArray()) {
                node.get("references").forEach(ref -> references.add(ref.asText()));
            }


            int wordCount = countWords(content);
            int minWords = type.getWordCount();

            // Проверка длины текста по типу документа
            if (minWords > 0 && wordCount < minWords) {
                log.warn(
                        "⚠️ Section '{}' (type: {}) is too short: {} words (expected ≥ {})",
                        title, type.name(), wordCount, minWords
                );
            } else {
                log.info("✅ Section '{}' OK: {} words (type: {})", title, wordCount, type.name());
            }
            SectionResponse sectionResponse = new SectionResponse(title, content, references);

            log.info(sectionResponse.toString());
            return sectionResponse;
        } catch (Exception e) {
            log.error("❌ Failed to parse section JSON: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to parse section structure from LLM response.", e);
        }
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }
}
