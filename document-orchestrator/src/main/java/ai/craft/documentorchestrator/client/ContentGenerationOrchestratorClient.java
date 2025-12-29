package ai.craft.documentorchestrator.client;

import ai.craft.documentorchestrator.dto.*;
import ai.craft.documentorchestrator.enums.DocumentType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

@HttpExchange("/api/v1/orchestrator")
public interface ContentGenerationOrchestratorClient {

    // ===========================================================
    // 🔹 STRUCTURE GENERATION
    // ===========================================================
    @PostExchange("/structure")
    Mono<StructureResponse> generateStructure(
            @RequestBody StructureRequest request,
            @RequestParam(name = "lang", defaultValue = "ru") String lang,
            @RequestParam(name = "type") DocumentType type
    );

    // ===========================================================
    // 🔹 CHAPTER CONTENT GENERATION
    // ===========================================================
    @PostExchange("/chapter-content")
    Mono<ChapterContentResponse> generateChapterContent(
            @RequestBody ChapterContentRequest request,
            @RequestParam(name = "lang", defaultValue = "ru") String lang,
            @RequestParam(name = "type") DocumentType type
    );

    // ===========================================================
    // 🔹 INTRODUCTION + CONCLUSION GENERATION
    // ===========================================================
    @PostExchange("/intro-conclusion")
    Mono<IntroConclusionResponse> generateIntroAndConclusion(
            @RequestBody StructureForGenerationRequest structure,
            @RequestParam(name = "lang", defaultValue = "ru") String lang,
            @RequestParam(name = "type") DocumentType type
    );

    // ===========================================================
    // 🔹 SECTION GENERATION
    // ===========================================================
    @PostExchange("/section")
    Mono<SectionResponse> generateSection(
            @RequestBody SectionRequest request,
            @RequestParam(name = "lang", defaultValue = "ru") String lang,
            @RequestParam(name = "type") DocumentType type
    );
}
