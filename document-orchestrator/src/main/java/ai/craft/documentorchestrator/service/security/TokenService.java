package ai.craft.documentorchestrator.service.security;

import ai.craft.craftaisecuritystarter.jwt.JwtTokenDataExtractor;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtTokenDataExtractor jwtTokenDataExtractor;

    /**
     * Извлекает userId из HttpOnly cookie "access_token"
     */
    public Long getUserIdFromRequest(HttpServletRequest request) throws Exception {
        String token = extractTokenFromCookie(request, "access_token");
        JWTClaimsSet claims = jwtTokenDataExtractor.getAllClaims(token);
        return Long.parseLong(claims.getSubject());
    }

    /**
     * Универсальный метод — позволяет извлекать любой claim (если понадобится позже)
     */
    public JWTClaimsSet getClaims(HttpServletRequest request) throws Exception {
        String token = extractTokenFromCookie(request, "access_token");
        return jwtTokenDataExtractor.getAllClaims(token);
    }

    // общий механизм извлечения cookie
    private String extractTokenFromCookie(HttpServletRequest request, String cookieName) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null)
            throw new RuntimeException("Cookies not found");

        return Arrays.stream(cookies)
                .filter(c -> cookieName.equals(c.getName()))
                .findFirst()
                .map(Cookie::getValue)
                .orElseThrow(() -> new RuntimeException(cookieName + " cookie not found"));
    }
}
