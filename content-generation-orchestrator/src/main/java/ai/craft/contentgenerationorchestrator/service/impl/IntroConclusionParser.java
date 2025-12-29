package ai.craft.contentgenerationorchestrator.service.impl;

import ai.craft.contentgenerationorchestrator.dto.IntroConclusionResponse;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.service.ContentParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class IntroConclusionParser implements ContentParser<IntroConclusionResponse> {

    private static final ObjectMapper mapper = new ObjectMapper();

    @Override
    public IntroConclusionResponse parse(String raw, DocumentType type) {
        try {
            String cleaned = raw
                    .replaceAll("```json", "")
                    .replaceAll("```", "")
                    .trim();

            IntroConclusionResponse response = mapper.readValue(cleaned, IntroConclusionResponse.class);

            if (response.introduction() == null || response.conclusion() == null) {
                log.warn("⚠️ Incomplete intro/conclusion response for type {}: {}", type, cleaned);
            }

            return response;
        } catch (Exception e) {
            log.error("❌ Failed to parse intro/conclusion for {}: {}", type, e.getMessage(), e);
            throw new RuntimeException("Failed to parse IntroConclusionResponse", e);
        }
    }
}
