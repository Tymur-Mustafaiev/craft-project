package ai.craft.authservice.grpc;

import ai.craft.authservice.security.JwtTokenProvider;
import com.nimbusds.jose.jwk.JWKSet;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@GrpcService
public class AuthGrpcService extends AuthServiceGrpc.AuthServiceImplBase {

    private static final Logger logger = LoggerFactory.getLogger(AuthGrpcService.class);

    private final JwtTokenProvider jwtTokenProvider;

    public AuthGrpcService(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public void getJwks(Auth.GetJwksRequest request, StreamObserver<Auth.GetJwksResponse> responseObserver) {
        try {
            JWKSet jwkSet = jwtTokenProvider.getJwkSet();
            String jwkJson = jwkSet.toJSONObject().toString();

            Auth.GetJwksResponse response = Auth.GetJwksResponse.newBuilder()
                    .setJwkSetJson(jwkJson)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (Exception e) {
            logger.error("Failed to get JWKSet via gRPC", e);
            responseObserver.onError(e);
        }
    }
}
