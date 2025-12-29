package ai.craft.craftaisecuritystarter.autoconfig;

import ai.craft.authservice.grpc.AuthServiceGrpc; // Новый импорт для Stub
import ai.craft.craftaisecuritystarter.grpc.AuthGrpcClient;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class GrpcClientAutoConfiguration {

    @GrpcClient("auth-service-client")
    private AuthServiceGrpc.AuthServiceBlockingStub authServiceStub;

    @Bean
    public AuthGrpcClient authGrpcClient() {
        // Теперь мы передаем внедренный stub в конструктор AuthGrpcClient
        return new AuthGrpcClient(authServiceStub);
    }
}