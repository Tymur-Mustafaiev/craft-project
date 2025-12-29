package ai.craft.craftaisecuritystarter.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.ParseException;
import java.util.Date;
import java.util.List;
import java.util.Optional;

public class JwtTokenDataExtractor {

    private final JwtTokenDecoder jwtTokenDecoder;
    private static final Logger logger = LoggerFactory.getLogger(JwtTokenDataExtractor.class);

    public JwtTokenDataExtractor(JwtTokenDecoder jwtTokenDecoder) {
        this.jwtTokenDecoder = jwtTokenDecoder;
    }

    /** Извлекает userId из токена, используя claim subject */
    public Long getUserId(String token) throws JOSEException, ParseException {
        logger.info("Extracting userId from token: {}", token);
        Optional<JWKSet> jwkSetOptional = jwtTokenDecoder.getJwkSet();
        if (jwkSetOptional.isEmpty()) {
            logger.error("Failed to fetch JWK set from auth-service");
            throw new RuntimeException("Failed to fetch JWK set from auth-service");
        }
        JWTClaimsSet claimsSet = jwtTokenDecoder.decodeToken(token, jwkSetOptional.get());
        return Long.parseLong(claimsSet.getSubject());
    }

    /** Извлекает userId из заголовка Authorization (Bearer токен) */
    public Long extractUserIdFromToken(String authorizationHeader) throws JOSEException, ParseException {
        logger.debug("Extracting userId from Authorization header: {}", authorizationHeader);
        String token = extractToken(authorizationHeader);
        return getUserId(token);
    }

    /** Извлекает список ролей из токена */
    public List<String> getRoles(String token) throws JOSEException, ParseException {
        logger.info("Extracting roles from token: {}", token);
        Optional<JWTClaimsSet> claimsSetOptional = getClaimsSet(token);
        return claimsSetOptional.map(c -> {
            try {
                return c.getStringListClaim("roles");
            } catch (ParseException e) {
                throw new RuntimeException(e);
            }
        }).orElse(null);
    }

    /** Получает все claims из токена */
    public JWTClaimsSet getAllClaims(String token) throws JOSEException, ParseException {
        logger.info("Extracting all claims from token: {}", token);
        Optional<JWTClaimsSet> claimsSetOptional = getClaimsSet(token);
        return claimsSetOptional.orElse(null);
    }

    /** Проверяет, истёк ли токен */
    public boolean isTokenExpired(String token) throws JOSEException, ParseException {
        Optional<JWTClaimsSet> claimsSetOptional = getClaimsSet(token);
        if (claimsSetOptional.isEmpty()) {
            logger.warn("Could not get claims from token, treating as expired");
            return true;
        }

        JWTClaimsSet claimsSet = claimsSetOptional.get();
        Date expiration = claimsSet.getExpirationTime();
        if (expiration == null) {
            logger.debug("Token has no expiration, treating as valid");
            return false;
        }

        boolean expired = expiration.before(new Date());
        if (expired) {
            logger.info("Token is expired: {}", expiration);
        }
        return expired;
    }

    /** Извлекает токен из заголовка Authorization */
    public String extractToken(String authorizationHeader) {
        logger.info("Extracting token from Authorization header: {}", authorizationHeader);
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7);
            logger.debug("Extracted token: {}", token);
            return token;
        }
        logger.warn("Invalid Authorization header: {}", authorizationHeader);
        throw new IllegalArgumentException("Invalid Authorization header");
    }

    /** Получает claimsSet из токена, используя JWKS */
    private Optional<JWTClaimsSet> getClaimsSet(String token) throws JOSEException, ParseException {
        Optional<JWKSet> jwkSetOptional = jwtTokenDecoder.getJwkSet();
        if (jwkSetOptional.isPresent()) {
            return Optional.of(jwtTokenDecoder.decodeToken(token, jwkSetOptional.get()));
        }
        return Optional.empty();
    }
}
