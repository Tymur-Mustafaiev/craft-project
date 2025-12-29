package ai.craft.contentgenerationorchestrator.config;

import ai.craft.contentgenerationorchestrator.client.ChatGPTServiceClient;
import ai.craft.contentgenerationorchestrator.client.GeminiServiceClient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.support.WebClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import io.netty.channel.ChannelOption;
import reactor.netty.http.client.HttpClient;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Value("${gemini.service.url}")
    private String geminiServiceUrl;

    @Value("${chatgpt.service.url}")
    private String chatgptServiceUrl;

    /**
     * Создает WebClient для взаимодействия с gemini-service с явным таймаутом.
     * Установлен таймаут ответа в 120 секунд (2 минуты).
     */
    @Bean
    public WebClient geminiWebClient() {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10000)
                .responseTimeout(Duration.ofSeconds(120));

        return WebClient.builder()
                .baseUrl(geminiServiceUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    /**
     * Создает WebClient для взаимодействия с chatgpt-service.
     * Рекомендуется также настроить таймаут для ChatGPT, если там есть Rate Limiter.
     */
    @Bean
    public WebClient chatgptWebClient() {
        HttpClient httpClient = HttpClient.create()
                .responseTimeout(Duration.ofSeconds(60));
        return WebClient.builder()
                .baseUrl(chatgptServiceUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }


    @Bean
    public GeminiServiceClient geminiServiceClient(WebClient geminiWebClient) {
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(geminiWebClient))
                .build();
        return factory.createClient(GeminiServiceClient.class);
    }

    @Bean
    public ChatGPTServiceClient chatGPTServiceClient(WebClient chatgptWebClient) {
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(chatgptWebClient))
                .build();
        return factory.createClient(ChatGPTServiceClient.class);
    }
}