package ai.craft.formattingservice.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@RequiredArgsConstructor
@Slf4j
public class StorageServiceClient {

    private final RestClient restClient;

    public String uploadDocument(byte[] content, String filename) {
        try {
            ByteArrayResource resource = new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return filename;
                }
            };

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", resource);

            // RestClient использует fluent builder
            return restClient
                    .post()
                    .uri("/api/v1/storage/document")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);

        } catch (Exception e) {
            log.error("Ошибка при загрузке документа '{}' в storage-service: {}", filename, e.getMessage(), e);
            throw new RestClientException("Failed to upload document", e);
        }
    }
}
