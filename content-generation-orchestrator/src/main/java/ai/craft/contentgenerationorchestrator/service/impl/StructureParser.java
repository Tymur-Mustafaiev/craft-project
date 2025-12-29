package ai.craft.contentgenerationorchestrator.service.impl;

import ai.craft.contentgenerationorchestrator.dto.ChapterDto;
import ai.craft.contentgenerationorchestrator.dto.SectionDto;
import ai.craft.contentgenerationorchestrator.dto.StructureResponse;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.exception.InvalidGenerationResponseException;
import ai.craft.contentgenerationorchestrator.service.ContentParser;
import ai.craft.contentgenerationorchestrator.util.JsonExtractor;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class StructureParser implements ContentParser<StructureResponse> {

    @Override
    public StructureResponse parse(String raw, DocumentType type) {

        try {
            log.info("Starting to parse {} structure response : {}", type, raw);

            JsonNode root = JsonExtractor.extractAndFixJson(raw);

            // --- Title ---
            String title = root.hasNonNull("title") ? root.get("title").asText() : "Untitled";
            log.info("🟢 Parsed title: {}", title);

            // --- Chapters ---
            List<ChapterDto> chapters = new ArrayList<>();
            if (root.has("chapters") && root.get("chapters").isArray()) {
                for (JsonNode ch : root.get("chapters")) {
                    String chapterTitle = ch.hasNonNull("title") ? ch.get("title").asText() : "Untitled chapter";
                    log.info("➡️ Chapter: {}", chapterTitle);

                    List<SectionDto> sections = new ArrayList<>();
                    if (ch.has("sections") && ch.get("sections").isArray()) {
                        for (JsonNode sec : ch.get("sections")) {
                            String sectionTitle = sec.hasNonNull("title") ? sec.get("title").asText() : "Untitled section";

                            // ⭐️ --- ИСПРАВЛЕНИЕ НАЧАЛО --- ⭐️
                            // 1. Создаем список для хинтов
                            List<String> contentHints = new ArrayList<>();

                            // 2. Проверяем, что поле есть, не null и является массивом
                            if (sec.hasNonNull("content_hints") && sec.get("content_hints").isArray()) {
                                // 3. Проходим по массиву хинтов и добавляем их в список
                                for (JsonNode hintNode : sec.get("content_hints")) {
                                    if (hintNode.isTextual()) {
                                        contentHints.add(hintNode.asText());
                                    }
                                }
                            }

                            // 4. Передаем полный список хинтов в конструктор
                            sections.add(new SectionDto(sectionTitle, "", contentHints));

                            // (Опционально) Улучшаем логгирование
                            log.info("   • Section: {} (Hints: {})", sectionTitle, contentHints.size());
                            // ⭐️ --- ИСПРАВЛЕНИЕ КОНЕЦ --- ⭐️
                        }
                    }

                    // content и conclusion пока не приходят — ставим пустые строки
                    chapters.add(new ChapterDto(chapterTitle, "", sections, ""));
                }
            } else {
                log.warn("⚠️ Root JSON has no 'chapters' array");
            }

            // Проверка, чтобы убедиться, что структура не пустая
            if (chapters.isEmpty()) {
                throw new InvalidGenerationResponseException("LLM returned JSON structure without a valid 'chapters' array.");
            }

            // introduction, conclusion, references — не приходят, поэтому заполняем пустыми
            StructureResponse result = new StructureResponse(title, "", chapters, "", List.of());
            log.info("✅ Parsed StructureResponse with {} chapters", chapters.size());
            return result;

        } catch (InvalidGenerationResponseException e) {
            // Перебрасываем, если это уже наше исключение
            throw e;
        } catch (Exception e) {
            // 💡 ИСПРАВЛЕНИЕ: Перехватываем любую другую ошибку (например, JsonParseException)
            // и перебрасываем ее как InvalidGenerationResponseException для активации ретрая
            log.error("❌ Failed to parse structure JSON. Throwing InvalidGenerationResponseException to trigger retry.", e);
            throw new InvalidGenerationResponseException("LLM returned malformed JSON for structure, parsing failed.", e);
        }
    }
}