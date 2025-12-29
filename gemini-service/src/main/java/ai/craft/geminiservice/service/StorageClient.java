package ai.craft.geminiservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class StorageClient {

    private final WebClient webClient;

    @Value("${storage.service.url}")
    private String storageServiceUrl;

    public String upload(byte[] data, String mimeType) {
        try {
            ByteArrayResource resource = new ByteArrayResource(data) {
                @Override
                public String getFilename() {
                    return "gemini_" + UUID.randomUUID() + getExtension(mimeType);
                }
            };

            LinkedMultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", resource);

            return webClient.post()
                    .uri(storageServiceUrl)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
        } catch (Exception e) {
            log.error("❌ Failed to upload image to storage: {}", e.getMessage());
            return null;
        }
    }

    private String getExtension(String mimeType) {
        if (mimeType == null) return ".bin";
        if (mimeType.contains("png")) return ".png";
        if (mimeType.contains("jpeg") || mimeType.contains("jpg")) return ".jpg";
        if (mimeType.contains("gif")) return ".gif";
        return ".bin";
    }
}
