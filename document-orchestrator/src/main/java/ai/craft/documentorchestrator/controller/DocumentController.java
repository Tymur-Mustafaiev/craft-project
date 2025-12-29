package ai.craft.documentorchestrator.controller;

import ai.craft.documentorchestrator.dto.DocumentFilesDto;
import ai.craft.documentorchestrator.dto.DocumentRequest;
import ai.craft.documentorchestrator.dto.DocumentStatusResponse;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.entity.DocumentEntity;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.service.DocumentOrchestratorService;
import ai.craft.documentorchestrator.service.DocumentService;
import ai.craft.documentorchestrator.service.UserService;
import ai.craft.documentorchestrator.service.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
@Slf4j
public class DocumentController {

    private final DocumentOrchestratorService documentOrchestratorService;
    private final DocumentService documentService;
    private final UserService userService;
    private final TokenService tokenService;

    /**
     * Получить список документов текущего пользователя (реактивно)
     */
    @GetMapping("/user")
    public Flux<DocumentEntity> getMyDocuments(HttpServletRequest request) {
        return extractUserId(request)
                .flatMapMany(userService::getDocumentsByUserMono);
    }

    /**
     * Получить документ по ID — доступ только владельцу
     */
    @GetMapping("/{documentId}")
    public Mono<DocumentEntity> getDocumentById(HttpServletRequest request,
                                                @PathVariable Long documentId) {
        return extractUserId(request)
                .flatMap(userId ->
                        documentOrchestratorService.getDocumentById(documentId)
                                .flatMap(doc -> {
                                    if (!doc.getUser().getId().equals(userId)) {
                                        return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied"));
                                    }
                                    return Mono.just(doc);
                                })
                );
    }

    /**
     * Запустить генерацию документа (по существующей структуре)
     */
    @PostMapping("/{documentId}/generate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<Void> generateDocument(HttpServletRequest request,
                                       @PathVariable Long documentId) {

        return extractUserId(request)
                .flatMap(userId -> documentOrchestratorService.generateDocument(userId, documentId))
                .doOnSubscribe(sub -> log.info("🔁 User requested generation of document {}", documentId))
                .doOnSuccess(v -> log.info("▶️ Generation triggered for document {}", documentId))
                .doOnError(e -> log.error("❌ Failed to trigger generation for document {}: {}", documentId, e.getMessage()));
    }


    /**
     * Получить файлы документа
     */
    @GetMapping("/{documentId}/files")
    public Mono<DocumentFilesDto> getDocumentFiles(HttpServletRequest request,
                                                   @PathVariable Long documentId) {
        return extractUserId(request)
                .flatMap(userId ->
                        documentOrchestratorService.getDocumentById(documentId)
                                .flatMap(doc -> {
                                    if (!doc.getUser().getId().equals(userId)) {
                                        return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied"));
                                    }
                                    return documentService.getDocumentFiles(documentId);
                                })
                );
    }

    /**
     * Получить статус документа
     */
    @GetMapping("/{documentId}/status")
    public Mono<DocumentStatusResponse> getStatus(HttpServletRequest request,
                                                  @PathVariable Long documentId) {
        return extractUserId(request)
                .flatMap(userId ->
                        documentOrchestratorService.getDocumentById(documentId)
                                .flatMap(doc -> {
                                    if (!doc.getUser().getId().equals(userId)) {
                                        return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied"));
                                    }
                                    return Mono.just(new DocumentStatusResponse(doc.getId(), doc.getStatus().name()));
                                })
                );
    }


    /**
     * Soft-delete документа текущим пользователем
     */
    @DeleteMapping("/{documentId}")
    public Mono<Void> deleteDocument(HttpServletRequest request, @PathVariable Long documentId) {
        return extractUserId(request)
                .flatMap(userId ->
                        documentOrchestratorService.getDocumentById(documentId)
                                .flatMap(doc -> {
                                    if (!doc.getUser().getId().equals(userId)) {
                                        return Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied"));
                                    }
                                    return documentService.softDeleteDocument(documentId);
                                })
                );
    }

    /**
     * Реактивная проверка токена и извлечение userId
     */
    private Mono<Long> extractUserId(HttpServletRequest request) {
        return Mono.fromCallable(() -> tokenService.getUserIdFromRequest(request))
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorMap(e -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Unauthorized: failed to extract User ID from token", e
                ));
    }
}
