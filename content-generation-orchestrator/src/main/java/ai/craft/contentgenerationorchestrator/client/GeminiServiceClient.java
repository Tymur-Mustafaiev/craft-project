package ai.craft.contentgenerationorchestrator.client;

import ai.craft.contentgenerationorchestrator.dto.GeminiRequest;
import ai.craft.contentgenerationorchestrator.dto.GeminiResponse;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

/**
 * Декларативный HTTP-клиент для взаимодействия с gemini-service.
 * Использует @HttpExchange для определения базового пути.
 */
@HttpExchange("/api/v1/gemini") // Базовый путь для gemini-service
public interface GeminiServiceClient {

    /**
     * Отправляет запрос на генерацию контента в gemini-service.
     *
     * @param request Запрос, содержащий промпт.
     * @return Mono<GeminiResponse> - Реактивный поток с ответом от Gemini.
     */
    @PostExchange("/generate")
    Mono<GeminiResponse> generate(@RequestBody GeminiRequest request);
}