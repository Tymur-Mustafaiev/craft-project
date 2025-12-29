package ai.craft.apigateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("auth-service", r -> r.path("/api/v1/auth/**")
                        .uri("http://auth-service:8086"))
                .route("chatgpt-service", r -> r.path("/api/v1/chatgpt/**")
                        .uri("http://chatgpt-service:8082"))
                .route("content-generation-orchestrator", r -> r.path("/api/v1/orchestrator/**")
                        .uri("http://content-generation-orchestrator:8083"))
                .route("document-orchestrator", r -> r.path("/api/v1/documents/**")
                        .uri("http://document-orchestrator:8085"))
                .route("formatting-service", r -> r.path("/api/v1/formatting/**")
                        .uri("http://formatting-service:8084"))
                .route("gemini-service", r -> r.path("/api/v1/gemini/**")
                        .uri("http://gemini-service:8081"))
                .route("storage-service", r -> r.path("/api/v1/storage/**")
                        .uri("http://storage-service:8888"))
                .build();
    }
}
