package ai.craft.documentorchestrator.controller;

import ai.craft.documentorchestrator.dto.DocumentRequest;
import ai.craft.documentorchestrator.dto.GeneratedDocumentResult;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.service.StructureGenerationService;
import ai.craft.documentorchestrator.service.security.TokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/documents/structure")
@RequiredArgsConstructor
@Slf4j
public class DocumentStructureController {

    private final StructureGenerationService structureGenerationService;
    private final TokenService tokenService;

    /**
     * POST /api/v1/documents/structure/generate
     * Генерация структуры + создание документа
     */
    @PostMapping("/generate")
    public Mono<GeneratedDocumentResult> generateStructure(HttpServletRequest request,
                                                           @RequestBody DocumentRequest body,
                                                           @RequestParam DocumentType type) {
        return extractUserId(request)
                .flatMap(userId ->
                        structureGenerationService.generateAndSaveStructure(userId, body.getTopic(), type)
                )
                .doOnSuccess(res -> log.info("🟢 Structure generated for new document: {}", res.documentId()))
                .doOnError(e -> log.error("❌ Failed to generate structure: {}", e.getMessage(), e));
    }

    /**
     * PUT /api/v1/documents/{documentId}/structure/regenerate
     * Перегенерация структуры у документа
     */
    @PutMapping("/{documentId}/regenerate")
    public Mono<GeneratedDocumentResult> regenerateStructure(HttpServletRequest request,
                                                             @PathVariable Long documentId,
                                                             @RequestBody DocumentRequest body) {
        return extractUserId(request)
                .flatMap(userId -> structureGenerationService.regenerateStructure(documentId, body.getTopic()))
                .doOnSuccess(res -> log.info("🔁 Structure regenerated for document {}", res.documentId()))
                .doOnError(e -> log.error("❌ Failed to regenerate structure for {}: {}", documentId, e.getMessage(), e));
    }

    /**
     * Извлекает userId из JWT (как в DocumentController)
     */
    private Mono<Long> extractUserId(HttpServletRequest request) {
        return Mono.fromCallable(() -> tokenService.getUserIdFromRequest(request))
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorMap(e ->
                        new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized: failed to extract user ID", e)
                );
    }
}
