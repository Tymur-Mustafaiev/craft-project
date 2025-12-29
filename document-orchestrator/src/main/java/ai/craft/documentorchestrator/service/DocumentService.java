package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.dto.DocumentFilesDto;
import ai.craft.documentorchestrator.entity.DocumentEntity;
import ai.craft.documentorchestrator.entity.UserEntity;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.exception.DocumentNotFoundException;
import ai.craft.documentorchestrator.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final PlatformTransactionManager transactionManager;

    // ---------------- Существующие методы ----------------
    public Mono<DocumentFilesDto> getDocumentFiles(Long documentId) {
        return Mono.fromCallable(() -> {
            DocumentEntity doc = findDocumentOrThrow(documentId);
            return DocumentFilesDto.builder()
                    .id(doc.getId())
                    .docxFileName(doc.getDocxFileName())
                    .pdfFileName(doc.getPdfFileName())
                    .build();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private <T> T runInTransaction(java.util.concurrent.Callable<T> action) {
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setIsolationLevelName("ISOLATION_READ_COMMITTED");
        txTemplate.setPropagationBehaviorName("PROPAGATION_REQUIRED");
        txTemplate.setReadOnly(false);
        txTemplate.setTimeout(30);
        return txTemplate.execute(status -> {
            try {
                return action.call();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private DocumentEntity findDocumentOrThrow(Long documentId) {
        return documentRepository.findWithAllRelations(documentId)
                .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));
    }

    public Mono<DocumentEntity> getDocumentReactive(Long id) {
        return Mono.fromCallable(() -> findDocumentOrThrow(id))
                .doOnNext(doc -> log.info("📄 Retrieved document: id={}, topic='{}', chapters={}",
                        doc.getId(), doc.getTopic(), doc.getChapters() != null ? doc.getChapters().size() : 0))
                .subscribeOn(Schedulers.boundedElastic());
    }

    // ---------------- Работа с файлами ----------------
    public Mono<Void> saveFileLinkReactive(Long documentId, String docxFileName, String pdfFileName, DocumentStatus status) {
        return Mono.fromRunnable(() -> runInTransaction(() -> {
            DocumentEntity doc = findDocumentOrThrow(documentId);
            if (docxFileName != null) doc.setDocxFileName(docxFileName);
            if (pdfFileName != null) doc.setPdfFileName(pdfFileName);
            doc.setStatus(status);
            documentRepository.save(doc);
            log.info("💾 Saved file links for document: id={}, docx='{}', pdf='{}', status={}",
                    documentId,
                    docxFileName != null ? docxFileName : "null",
                    pdfFileName != null ? pdfFileName : "null",
                    status);
            return null;
        })).subscribeOn(Schedulers.boundedElastic()).then();
    }

    public byte[] getFileBytesByLink(Long documentId, boolean isDocx) {
        return runInTransaction(() -> {
            DocumentEntity doc = findDocumentOrThrow(documentId);
            String filePath = isDocx ? doc.getDocxFileName() : doc.getPdfFileName();
            if (filePath == null || filePath.isBlank())
                throw new DocumentNotFoundException((isDocx ? "DOCX" : "PDF") + " content missing for id=" + documentId);

            File file = new File(filePath);
            if (!file.exists())
                throw new DocumentNotFoundException("File does not exist at path: " + filePath);

            try {
                return Files.readAllBytes(file.toPath());
            } catch (IOException e) {
                throw new RuntimeException("Failed to read file: " + filePath, e);
            }
        });
    }

    public byte[] getDocxBytes(Long documentId) {
        return getFileBytesByLink(documentId, true);
    }

    public byte[] getPdfBytes(Long documentId) {
        return getFileBytesByLink(documentId, false);
    }

    // ---------------- Новые методы ----------------

    /**
     * Получение документов текущего пользователя (не удалённые)
     */
    public Flux<DocumentEntity> getDocumentsByUserId(Long userId) {
        return Flux.fromIterable(documentRepository.findAllByUserIdAndDeletedFalse(userId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Soft-delete документа (deleted = true)
     */
    public Mono<Void> softDeleteDocument(Long documentId) {
        return Mono.fromCallable(() -> {
            DocumentEntity doc = findDocumentOrThrow(documentId);
            doc.setDeleted(true);
            documentRepository.save(doc);
            log.info("🗑 Soft-deleted document: id={}", documentId);
            return null;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }
}
