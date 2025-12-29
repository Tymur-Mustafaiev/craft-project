package ai.craft.contentgenerationorchestrator.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatGPTRequest {
    private String prompt;
    private double temperature;
    private List<Message> messages;

    public ChatGPTRequest(String prompt) {
        this.prompt = prompt;
        this.temperature = 0.4;
        this.messages = List.of(
                new Message("system", "You are an expert academic editor. Polish the user text for clarity, cohesion, formal academic tone, and add light connective phrases. Keep meaning. Do not add headings."),
                new Message("user", prompt)
        );
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Message {
        private String role;
        private String content;
    }
}
