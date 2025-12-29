package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.dto.DocumentDownloadResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentDownloadService {

    private final DocumentService documentService;
    private static final Duration FILE_READY_TIMEOUT = Duration.ofSeconds(2);

    /**
     * Получение документа для скачивания (docx/pdf) с ожиданием готовности файла
     */
    public Mono<DocumentDownloadResponse> getGeneratedDocumentReactive(Long documentId, String fileType) {
        return Mono.defer(() -> documentService.getDocumentReactive(documentId))
                .flatMap(doc -> waitForFileReady(documentId, fileType, 10) // 10 попыток ожидания
                        .map(fileBytes -> {
                            String filename;
                            MediaType mediaType;

                            switch (fileType.toLowerCase()) {
                                case "docx" -> {
                                    filename = "document.docx";
                                    mediaType = MediaType.parseMediaType(
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                    );
                                }
                                case "pdf" -> {
                                    filename = "document.pdf";
                                    mediaType = MediaType.APPLICATION_PDF;
                                }
                                default -> throw new IllegalArgumentException("Unsupported file type: " + fileType);
                            }

                            log.info("📦 Document {} ready for download ({})", documentId, fileType);
                            return new DocumentDownloadResponse(fileBytes, filename, mediaType);
                        })
                ).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Рекурсивное ожидание готовности файла и чтение его содержимого
     */
    private Mono<byte[]> waitForFileReady(Long documentId, String fileType, int retriesLeft) {
        return Mono.defer(() -> {
            byte[] fileBytes = "docx".equalsIgnoreCase(fileType)
                    ? documentService.getDocxBytes(documentId)
                    : documentService.getPdfBytes(documentId);

            if (fileBytes != null && fileBytes.length > 0) {
                return Mono.just(fileBytes);
            } else if (retriesLeft > 0) {
                log.info("⌛ Document {} ({}) not ready, waiting...", documentId, fileType);
                return Mono.delay(FILE_READY_TIMEOUT)
                        .flatMap(d -> waitForFileReady(documentId, fileType, retriesLeft - 1));
            } else {
                return Mono.error(new IllegalStateException(
                        "Document not ready for download after retries: " + documentId));
            }
        });
    }
}
