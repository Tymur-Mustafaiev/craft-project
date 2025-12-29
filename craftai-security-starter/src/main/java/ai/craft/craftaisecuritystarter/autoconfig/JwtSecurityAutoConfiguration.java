package ai.craft.craftaisecuritystarter.autoconfig;

import ai.craft.craftaisecuritystarter.grpc.AuthGrpcClient;
import ai.craft.craftaisecuritystarter.jwt.JwtTokenDataExtractor;
import ai.craft.craftaisecuritystarter.jwt.JwtTokenDecoder;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class JwtSecurityAutoConfiguration {

    private final AuthGrpcClient authGrpcClient;

    public JwtSecurityAutoConfiguration(AuthGrpcClient authGrpcClient) {
        this.authGrpcClient = authGrpcClient;
    }

    @Bean
    public JwtTokenDecoder jwtTokenDecoder() {
        return new JwtTokenDecoder(authGrpcClient); // передаем клиент
    }

    @Bean
    public JwtTokenDataExtractor jwtTokenDataExtractor(JwtTokenDecoder decoder) {
        return new JwtTokenDataExtractor(decoder);
    }

}
