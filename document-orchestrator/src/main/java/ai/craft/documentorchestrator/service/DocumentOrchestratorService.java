package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.dto.DocumentRequest;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.entity.DocumentEntity;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import ai.craft.documentorchestrator.util.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentOrchestratorService {

    private final PersistenceService persistenceService;
    private final GenerationPipeline generationPipeline;
    private final UserService userService;

    // =============================
    // Проверка принадлежности документа пользователю
    // =============================
    private Mono<DocumentEntity> verifyOwnership(Long userId, Long documentId) {
        return persistenceService.getDocumentById(documentId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Document not found: " + documentId)))
                .flatMap(doc -> {
                    if (doc.getUser() == null) {
                        return Mono.error(new IllegalStateException("Document has no user assigned"));
                    }
                    if (!doc.getUser().getId().equals(userId)) {
                        return Mono.error(new SecurityException("User is not allowed to modify this document"));
                    }
                    return Mono.just(doc);
                });
    }


    /**
     * Получает документ по ID
     */
    public Mono<DocumentEntity> getDocumentById(Long id) {
        return persistenceService.getDocumentById(id);
    }

    /**
     * Запускает генерацию документа по готовой структуре (StructureResponse)
     * ⚠️ предварительно проверяем, что документ принадлежит пользователю
     */
    public Mono<Void> generateDocument(Long userId, Long id) {
        return verifyOwnership(userId, id) // 🔍 проверка, что документ принадлежит пользователю
                .flatMap(doc -> generationPipeline.runWithStructure(id)) // 🚀 запуск пайплайна
                .doOnSuccess(result ->
                        log.info("🚀 Document {} generation (with structure) started by user {}", id, userId)
                )
                .doOnError(e ->
                        log.error("❌ Generation failed for document {}: {}", id, e.getMessage(), e)
                );
    }

}
