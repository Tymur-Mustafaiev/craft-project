//package ai.craft.apigateway.config;
//
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpMethod;
//import org.springframework.web.cors.CorsConfiguration;
//import org.springframework.web.cors.reactive.CorsWebFilter;
//import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
//
//import java.util.List;
//
//@Configuration
//public class CorsGlobalConfig {
//
//    @Bean
//    public CorsWebFilter corsWebFilter() {
//        CorsConfiguration config = new CorsConfiguration() {
//            @Override
//            public String checkOrigin(String requestOrigin) {
//                // Список разрешенных origin
//                List<String> allowedOrigins = List.of(
//                        "http://localhost:3000",
//                        "http://89.208.106.79:3000",
//                        "http://89.208.106.79",
//                        "https://craft-ai.org"
//                );
//                if (requestOrigin != null && allowedOrigins.contains(requestOrigin)) {
//                    return requestOrigin; // Возвращаем origin запроса, чтобы credentials работали
//                }
//                return null; // Не разрешенный origin
//            }
//        };
//
//        config.setAllowCredentials(true);
//
//        config.setAllowedMethods(List.of(
//                HttpMethod.GET.name(),
//                HttpMethod.POST.name(),
//                HttpMethod.PUT.name(),
//                HttpMethod.DELETE.name(),
//                HttpMethod.OPTIONS.name()
//        ));
//
//        config.setAllowedHeaders(List.of("*"));
//        config.setExposedHeaders(List.of(
//                HttpHeaders.AUTHORIZATION,
//                HttpHeaders.CONTENT_TYPE,
//                HttpHeaders.CONTENT_LENGTH,
//                HttpHeaders.LOCATION,
//                "X-Total-Count"
//        ));
//
//        config.setMaxAge(1728000L); // 20 дней
//
//        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
//        source.registerCorsConfiguration("/**", config);
//
//        return new CorsWebFilter(source);
//    }
//}
