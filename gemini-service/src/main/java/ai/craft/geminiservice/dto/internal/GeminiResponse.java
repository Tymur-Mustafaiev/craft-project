package ai.craft.geminiservice.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeminiResponse {
    private String text;
    private String error;
    private List<String> relevantImageUrls;
    private List<GeminiFile> inlineFiles;
}