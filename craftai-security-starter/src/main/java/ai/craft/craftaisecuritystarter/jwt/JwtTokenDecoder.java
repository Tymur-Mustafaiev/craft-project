package ai.craft.craftaisecuritystarter.jwt;

import ai.craft.craftaisecuritystarter.grpc.AuthGrpcClient;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.ParseException;
import java.util.Optional;

public class JwtTokenDecoder {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenDecoder.class);

    private final AuthGrpcClient authClient;

    public JwtTokenDecoder(AuthGrpcClient authClient) {
        this.authClient = authClient;
    }

    public JWTClaimsSet decodeToken(String token, JWKSet jwkSet) throws JOSEException, ParseException {
        SignedJWT signedJWT = SignedJWT.parse(token);

        JWSVerifier verifier = null;
        for (JWK jwk : jwkSet.getKeys()) {
            if (jwk instanceof RSAKey rsaKey) {
                verifier = new RSASSAVerifier(rsaKey);
                break;
            }
        }

        if (verifier == null) {
            throw new JOSEException("No matching JWK found for token");
        }

        if (!signedJWT.verify(verifier)) {
            throw new JOSEException("Invalid JWT signature");
        }

        return signedJWT.getJWTClaimsSet();
    }

    public Optional<JWKSet> getJwkSet() {
        try {
            String jwkSetJson = authClient.getJwksJson();
            if (jwkSetJson == null || jwkSetJson.isEmpty()) {
                return Optional.empty();
            }

            JWKSet jwkSet = JWKSet.parse(jwkSetJson);
            return Optional.of(jwkSet);
        } catch (ParseException e) {
            logger.error("Failed to parse JWK set JSON", e);
            return Optional.empty();
        } catch (Exception e) {
            logger.error("Failed to fetch JWK set via gRPC", e);
            return Optional.empty();
        }
    }
}
