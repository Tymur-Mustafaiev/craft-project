package ai.craft.documentorchestrator.config;

import ai.craft.documentorchestrator.client.ContentGenerationOrchestratorClient;
import ai.craft.documentorchestrator.client.FormattingServiceClient;
import ai.craft.documentorchestrator.client.SubscriptionServiceClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.support.WebClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
public class WebClientConfig {

    @Value("${content-generation-orchestrator.url}")
    private String generationOrchestratorUrl;

    @Value("${formatting-service.url}")
    private String formattingServiceUrl;

    @Value("${subscription-service.url}")
    private String subscriptionServiceUrl;

    @Bean
    public SubscriptionServiceClient subscriptionServiceClient(WebClient subscriptionWebClient) {
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(subscriptionWebClient))
                .build();
        return factory.createClient(SubscriptionServiceClient.class);
    }

    @Bean
    public WebClient subscriptionWebClient() {
        return WebClient.builder()
                .baseUrl(subscriptionServiceUrl)
                .build();
    }

    @Bean
    public WebClient generationWebClient() {
        return WebClient.builder()
                .baseUrl(generationOrchestratorUrl)
                .build();
    }

    @Bean
    public WebClient formattingWebClient() {
        return WebClient.builder()
                .baseUrl(formattingServiceUrl)
                .build();
    }

    @Bean
    public ContentGenerationOrchestratorClient generationOrchestratorClient(WebClient generationWebClient) {
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(generationWebClient))
                .build();
        return factory.createClient(ContentGenerationOrchestratorClient.class);
    }

    @Bean
    public FormattingServiceClient formattingServiceClient(WebClient formattingWebClient) {
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(formattingWebClient))
                .build();
        return factory.createClient(FormattingServiceClient.class);
    }
}
