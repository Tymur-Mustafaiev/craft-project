package ai.craft.documentorchestrator.client;

import ai.craft.documentorchestrator.dto.DocumentDto;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

@HttpExchange("/api/v1/formatting")
public interface FormattingServiceClient {

    @PostExchange("/export/docx")
    Mono<String> exportToDocx(@RequestBody DocumentDto document);

    @PostExchange("/export/pdf")
    Mono<String> exportToPdf(@RequestBody DocumentDto document);

}
