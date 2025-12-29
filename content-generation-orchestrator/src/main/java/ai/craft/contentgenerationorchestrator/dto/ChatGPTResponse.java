package ai.craft.contentgenerationorchestrator.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatGPTResponse {
    private String content;
    private String sectionTitle;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Choice {
        private Message message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Message {
        private String role;
        private String content;
    }

    private List<Choice> choices;

    public String getContent() {
        if (choices == null || choices.isEmpty()) return content != null ? content : "No content generated.";
        Choice c = choices.get(0);
        if (c == null || c.getMessage() == null) return "No content generated.";
        return c.getMessage().getContent();
    }
}
