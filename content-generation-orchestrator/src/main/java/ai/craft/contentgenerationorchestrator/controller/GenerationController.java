package ai.craft.contentgenerationorchestrator.controller;

import ai.craft.contentgenerationorchestrator.dto.*;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.enums.Language;
import ai.craft.contentgenerationorchestrator.service.OrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1/orchestrator")
//@CrossOrigin(origins = "http://localhost:3000")
@RequiredArgsConstructor
@Slf4j
public class GenerationController {

    private final OrchestrationService orchestrationService;

    // ===========================================================
    // 🔹 STRUCTURE GENERATION
    // ===========================================================
    @PostMapping("/structure")
    public Mono<StructureResponse> generateStructure(
            @RequestBody StructureRequest request,
            @RequestParam(defaultValue = "ru") String lang,
            @RequestParam DocumentType type) {

        if (isBlank(request.getTopic())) {
            return Mono.error(new IllegalArgumentException("Topic cannot be blank"));
        }

        Language language = Language.from(lang);
        log.info("🌐 [{}] Generating structure for topic: '{}' as document type: {}",
                language.getCode(), request.getTopic(), type);

        return orchestrationService.generateStructure(request, language, type)
                .doOnSuccess(s -> log.info("✅ [{}] Structure generated for '{}'", language.getCode(), request.getTopic()))
                .doOnError(e -> log.error("❌ [{}] Structure generation failed for '{}'", language.getCode(), request.getTopic(), e));
    }

// ===========================================================
// 🔹 CHAPTER CONTENT GENERATION
// ===========================================================
    @PostMapping("/chapter-content")
    public Mono<ChapterContentResponse> generateChapterContent(
            @RequestBody ChapterContentRequest request,
            @RequestParam(defaultValue = "ru") String lang,
            @RequestParam DocumentType type) {

        if (request == null || isBlank(request.title())) {
            return Mono.error(new IllegalArgumentException("Chapter title cannot be blank"));
        }

        Language language = Language.from(lang);
        log.info("🌐 [{}] Generating content for chapter: '{}' as document type: {}",
                language.getCode(), request.title(), type);

        return orchestrationService.generateChapterContent(request, language, type)
                .doOnSuccess(s -> log.info("✅ [{}] Chapter content generated for '{}'", language.getCode(), request.title()))
                .doOnError(e -> log.error("❌ [{}] Chapter content generation failed for '{}'", language.getCode(), request.title(), e));
    }


// ===========================================================
// 🔹 INTRODUCTION + CONCLUSION GENERATION (обновлённый)
// ===========================================================
    @PostMapping("/intro-conclusion")
    public Mono<IntroConclusionResponse> generateIntroAndConclusion(
            @RequestBody StructureForGenerationRequest request,
            @RequestParam(defaultValue = "ru") String lang,
            @RequestParam DocumentType type) {

        if (request == null || isBlank(request.title())) {
            return Mono.error(new IllegalArgumentException("Structure or title cannot be blank"));
        }

        Language language = Language.from(lang);
        log.info("🌐 [{}] Generating introduction and conclusion for: '{}' as document type: {}",
                language.getCode(), request.title(), type);

        return orchestrationService.generateIntroAndConclusion(request, language, type)
                .doOnSuccess(s -> log.info("✅ [{}] Introduction and conclusion generated for '{}'", language.getCode(), request.title()))
                .doOnError(e -> log.error("❌ [{}] Intro/Conclusion generation failed for '{}'", language.getCode(), request.title(), e));
    }



    // ===========================================================
    // 🔹 SECTION GENERATION
    // ===========================================================
    @PostMapping("/section")
    public Mono<SectionResponse> generateSection(
            @RequestBody SectionRequest request,
            @RequestParam(defaultValue = "ru") String lang,
            @RequestParam DocumentType type) {

        if (isBlank(request.getSectionTitle())) {
            return Mono.error(new IllegalArgumentException("Section title cannot be blank"));
        }

        Language language = Language.from(lang);
        log.info("🌐 [{}] Generating section: '{}' as document type: {}",
                language.getCode(), request.getSectionTitle(), type);

        // Используем batch-метод для единственной секции
        return orchestrationService.generateSectionsBatch(List.of(request), language, type)
                .map(list -> list.isEmpty()
                        ? new SectionResponse(request.getSectionTitle(), "", new ArrayList<>())
                        : list.getFirst())
                .doOnSuccess(s -> log.info("✅ [{}] Section '{}' generated", language.getCode(), request.getSectionTitle()))
                .doOnError(e -> log.error("❌ [{}] Section '{}' generation failed", language.getCode(), request.getSectionTitle(), e));
    }


    // ===========================================================
    // 🔹 UTILITY
    // ===========================================================
    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
