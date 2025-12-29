package ai.craft.chatgptservice.service;

import ai.craft.chatgptservice.config.OpenAiApiConfig;
import ai.craft.chatgptservice.dto.external.OpenAiApiRequest;
import ai.craft.chatgptservice.dto.external.OpenAiApiRequest.Message;
import ai.craft.chatgptservice.dto.external.OpenAiApiResponse;
import ai.craft.chatgptservice.dto.internal.ChatGPTResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatGPTService {

    private final WebClient.Builder webClientBuilder;
    private final OpenAiApiConfig openAiApiConfig;

    public Mono<ChatGPTResponse> generateContent(String prompt) {
        List<Message> messages = List.of(
                new Message("system", "You are a helpful assistant."),
                new Message("user", prompt)
        );

        OpenAiApiRequest request = new OpenAiApiRequest(
                "gpt-3.5-turbo",
                messages,
                0.7
        );

        return webClientBuilder.baseUrl(openAiApiConfig.getUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + openAiApiConfig.getKey())
                .build()
                .post()
                .bodyValue(request)
                .retrieve()
                .bodyToMono(OpenAiApiResponse.class)
                .retryWhen(Retry.backoff(2, Duration.ofSeconds(1))
                        .maxBackoff(Duration.ofSeconds(10))
                        .jitter(0.5)
                        .filter(this::isRetryableError)
                        .onRetryExhaustedThrow((retryBackoffSpec, retrySignal) ->
                                new RuntimeException("OpenAI API: Retries exhausted after " + retrySignal.totalRetries()
                                        + " attempts. Last error: " + retrySignal.failure().getMessage(), retrySignal.failure())
                        ))
                .map(this::mapToInternalResponse);
    }

    private ChatGPTResponse mapToInternalResponse(OpenAiApiResponse externalResponse) {
        String generatedText = externalResponse.getChoices().stream()
                .findFirst()
                .map(choice -> choice.getMessage().getContent())
                .orElse("No content generated.");
        return new ChatGPTResponse(generatedText);
    }

    private boolean isRetryableError(Throwable throwable) {
        if (throwable instanceof WebClientResponseException ex) {
            HttpStatusCode statusCode = ex.getStatusCode();
            return statusCode.value() == HttpStatus.TOO_MANY_REQUESTS.value() || statusCode.is5xxServerError();
        }
        // Retry на временные сетевые ошибки
        return true;
    }
}
