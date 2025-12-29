package ai.craft.chatgptservice.controller;

import ai.craft.chatgptservice.dto.internal.ChatGPTRequest;
import ai.craft.chatgptservice.dto.internal.ChatGPTResponse;
import ai.craft.chatgptservice.service.ChatGPTService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/chatgpt")
@RequiredArgsConstructor
public class ChatGPTController {

    private final ChatGPTService chatGPTService;

    /**
     * Обрабатывает входящие HTTP POST-запросы для генерации контента через ChatGPT.
     * Принимает GeminiRequest с промптом и делегирует его обработку GeminiService.
     *
     * @param request Объект GeminiRequest, содержащий промпт.
     * @return Mono<GeminiResponse> - Реактивный поток с сгенерированным контентом.
     */
    @PostMapping("/generate")
    public Mono<ChatGPTResponse> generate(@RequestBody ChatGPTRequest request) {
        return chatGPTService.generateContent(request.getPrompt());
    }
}
