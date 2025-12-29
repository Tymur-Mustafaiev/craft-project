package ai.craft.contentgenerationorchestrator.client;

import ai.craft.contentgenerationorchestrator.dto.ChatGPTRequest;
import ai.craft.contentgenerationorchestrator.dto.ChatGPTResponse;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

/**
 * Декларативный HTTP-клиент для взаимодействия с chatgpt-service.
 * Использует @HttpExchange для определения базового пути.
 */
@HttpExchange("/api/v1/chatgpt") // Базовый путь для chatgpt-service
public interface ChatGPTServiceClient {

    /**
     * Отправляет запрос на генерацию контента в chatgpt-service.
     *
     * @param request Запрос, содержащий промпт.
     * @return Mono<ChatGPTResponse> - Реактивный поток с ответом от ChatGPT.
     */
    @PostExchange("/generate")
    Mono<ChatGPTResponse> generate(@RequestBody ChatGPTRequest request);
}
