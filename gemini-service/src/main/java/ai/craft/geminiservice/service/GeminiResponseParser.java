package ai.craft.geminiservice.service;

import ai.craft.geminiservice.dto.internal.GeminiFile;
import ai.craft.geminiservice.dto.internal.GeminiResponse;
import com.google.genai.ResponseStream;
import com.google.genai.types.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class GeminiResponseParser {

    private final StorageClient storageClient;
    private final UrlExtractor urlExtractor;

    public GeminiResponse parse(ResponseStream<GenerateContentResponse> responseStream) {
        StringBuilder fullText = new StringBuilder();
        Set<String> imageUrls = new LinkedHashSet<>();
        List<GeminiFile> inlineFiles = new ArrayList<>();

        for (GenerateContentResponse res : responseStream) {
            res.candidates().flatMap(candidates -> candidates.stream().findFirst()
                    .flatMap(Candidate::content)
                    .flatMap(Content::parts)).ifPresent(parts -> {
                for (Part part : parts) {
                    part.text().ifPresent(textPart -> {
                        fullText.append(textPart);
                        imageUrls.addAll(urlExtractor.extract(textPart));
                    });
                    part.inlineData().ifPresent(blob -> processInlineData(blob, inlineFiles, imageUrls));
                }
            });
        }

        String result = fullText.toString().trim();
        if (result.isEmpty() && imageUrls.isEmpty() && inlineFiles.isEmpty()) {
            log.warn("⚠️ Gemini returned empty response");
            return GeminiResponse.builder().error("Gemini returned empty response").build();
        }

        return GeminiResponse.builder()
                .text(result)
                .relevantImageUrls(new ArrayList<>(imageUrls))
                .inlineFiles(inlineFiles)
                .build();
    }

    private void processInlineData(Blob blob, List<GeminiFile> inlineFiles, Set<String> imageUrls) {
        blob.data().ifPresent(data -> {
            String mimeType = blob.mimeType().orElse("application/octet-stream");
            String storageUrl = storageClient.upload(data, mimeType);

            inlineFiles.add(GeminiFile.builder()
                    .mimeType(mimeType)
                    .base64Data(Base64.getEncoder().encodeToString(data))
                    .build());

            if (storageUrl != null) {
                imageUrls.add(storageUrl);
                log.info("🖼️ Stored inline image at {}", storageUrl);
            }
        });
    }
}
