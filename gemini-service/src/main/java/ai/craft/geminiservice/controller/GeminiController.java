package ai.craft.geminiservice.controller;

import ai.craft.geminiservice.dto.internal.GeminiRequest;
import ai.craft.geminiservice.dto.internal.GeminiResponse;
import ai.craft.geminiservice.service.GeminiService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/gemini")
@RequiredArgsConstructor
public class GeminiController {

    private final GeminiService geminiService;

    @PostMapping("/generate")
    public Mono<GeminiResponse> generate(@RequestBody GeminiRequest request) {
        return geminiService.generateContent(request.getPrompt());
    }
}