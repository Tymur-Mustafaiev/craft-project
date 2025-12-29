package ai.craft.authservice.service;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
public class CookieService {

    /**
     * Creates an HTTP-only cookie compatible with localhost development.
     */
    public String createCookie(String name, String value, int maxAgeSeconds) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)                      // ИСПРАВЛЕНО: Должно быть true для HTTPS
                .sameSite("Lax")                   // Lax подходит для Same-Site/Subdomain
                .path("/")
                .domain("craft-ai.org")            // ИСПРАВЛЕНО: Устанавливаем родительский домен для наследования
                .maxAge(maxAgeSeconds)
                .build()
                .toString();
    }

    /**
     * Clears (removes) a cookie.
     */
    public String clearCookie(String name) {
        return ResponseCookie.from(name, "")
                .httpOnly(true)
                .secure(true)                    // ИСПРАВЛЕНО: Должно быть true
                .sameSite("Lax")
                .domain("craft-ai.org")          // ИСПРАВЛЕНО: Должен совпадать с доменом установки
                .path("/")
                .maxAge(0)
                .build()
                .toString();
    }
}