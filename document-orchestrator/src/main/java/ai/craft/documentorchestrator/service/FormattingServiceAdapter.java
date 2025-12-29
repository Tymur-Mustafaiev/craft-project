package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.client.FormattingServiceClient;
import ai.craft.documentorchestrator.dto.DocumentDto;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.util.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Slf4j
public class FormattingServiceAdapter {

    private final FormattingServiceClient formattingClient;
    private final DocumentService documentService;

    public Mono<Void> formatAndSave(Long documentId) {
        return documentService.getDocumentReactive(documentId)
                .flatMap(doc -> {
                    DocumentDto dto = DocumentMapper.toDto(doc);
                    if (dto == null || dto.getChapters() == null) {
                        log.warn("⚠️ Document DTO or chapters are empty for document id={}", documentId);
                        return Mono.empty();
                    }

                    log.info("⚙️ Starting formatting for document id={}", documentId);

                    Mono<String> docxLinkMono = formattingClient.exportToDocx(dto)
                            .doOnError(e -> log.error("❌ Failed to export DOCX for document {}: {}", documentId, e.getMessage(), e));

                    Mono<String> pdfLinkMono = formattingClient.exportToPdf(dto)
                            .doOnError(e -> log.error("❌ Failed to export PDF for document {}: {}", documentId, e.getMessage(), e));

                    return Mono.zip(docxLinkMono, pdfLinkMono)
                            .flatMap(tuple -> {
                                String docxLink = tuple.getT1();
                                String pdfLink = tuple.getT2();

                                return documentService.saveFileLinkReactive(
                                        documentId,
                                        docxLink,
                                        pdfLink,
                                        DocumentStatus.FORMATTED
                                ).doOnSuccess(v -> log.info("✅ Formatting completed and links saved for document id={}", documentId));
                            });
                });
    }

}
