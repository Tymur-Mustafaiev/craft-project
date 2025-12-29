package ai.craft.craftaisecuritystarter.grpc;

import ai.craft.authservice.grpc.Auth;
import ai.craft.authservice.grpc.AuthServiceGrpc;
// import io.grpc.ManagedChannel; // Удалить
// import io.grpc.ManagedChannelBuilder; // Удалить
// import org.springframework.stereotype.Service; // Можно добавить, если нужно для других целей, но для @Bean не обязательно

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AuthGrpcClient {

    private static final Logger logger = LoggerFactory.getLogger(AuthGrpcClient.class);

    private final AuthServiceGrpc.AuthServiceBlockingStub blockingStub;

    // --- Измененный конструктор: принимает готовый stub ---
    public AuthGrpcClient(AuthServiceGrpc.AuthServiceBlockingStub blockingStub) {
        this.blockingStub = blockingStub;
    }

    public String getJwksJson() {
        try {
            Auth.GetJwksRequest request = Auth.GetJwksRequest.newBuilder().build();
            Auth.GetJwksResponse response = blockingStub.getJwks(request);
            return response.getJwkSetJson();
        } catch (Exception e) {
            logger.error("Failed to fetch JWKS via gRPC", e);
            return null;
        }
    }
}