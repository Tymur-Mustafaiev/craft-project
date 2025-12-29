package ai.craft.geminiservice.config;

import com.google.genai.Client;
import com.google.genai.types.ClientOptions;
import com.google.genai.types.HttpOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Optional;

@Configuration
public class GeminiClientConfig {

    /**
     * Конфигурация клиента Gemini с увеличенным таймаутом HTTP-запросов.
     * Работает с текущей версией Google GenAI SDK (где HttpOptions имеет только поле timeout).
     */
    @Bean
    public Client geminiClient(@Value("${gemini.api.key}") String apiKey) {

        // Устанавливаем общий таймаут (в миллисекундах)
        HttpOptions httpOptions = HttpOptions.builder()
                .timeout(600_000) // 5 минут = 300 000 мс
                .apiVersion("v1beta") // можно указать версию API явно
                .build();

        // Клиентские опции (можно оставить минимальные)
        ClientOptions clientOptions = ClientOptions.builder()
                .maxConnections(100)
                .build();

        // Создание клиента
        return Client.builder()
                .apiKey(apiKey)
                .httpOptions(httpOptions)
                .clientOptions(clientOptions)
                .build();
    }
}
