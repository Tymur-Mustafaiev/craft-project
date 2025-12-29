//package ai.craft.authservice.config;
//
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.web.servlet.config.annotation.CorsRegistry;
//import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
//
//@Configuration
//public class CorsConfig {
//
//    @Bean
//    public WebMvcConfigurer corsConfigurer() {
//        return new WebMvcConfigurer() {
//            @Override
//            public void addCorsMappings(CorsRegistry registry) {
//                registry.addMapping("/**")
//                        // Nginx отдаёт "*" в примере
//                        .allowedOrigins("*")
//                        // Nginx разрешает POST, OPTIONS
//                        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
//                        // Разрешаем Content-Type и Authorization
//                        .allowedHeaders("Content-Type", "Authorization")
//                        // Max-Age nginx ставит — Spring сам выставит при надобности
//                        .maxAge(1728000);
//                // .allowCredentials(true) — Убирать, если origin == "*"
//            }
//        };
//    }
//}
