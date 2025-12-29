package ai.craft.authservice.controller;

import ai.craft.authservice.dto.JwtAuthResponse;
import ai.craft.authservice.service.CookieService;
import ai.craft.authservice.service.OAuth2AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/oauth2")
public class OAuth2Controller {

    private final OAuth2AuthService oAuth2AuthService;
    private final CookieService cookieService;

    public OAuth2Controller(OAuth2AuthService oAuth2AuthService,
                            CookieService cookieService) {
        this.oAuth2AuthService = oAuth2AuthService;
        this.cookieService = cookieService;
    }

    /**
     * Handles OAuth2 login flow. Exchanges authorization code for tokens and sets secure cookies.
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestParam("code") String code,
            @RequestParam("codeVerifier") String codeVerifier,
            @RequestParam("provider") String provider) {

        JwtAuthResponse jwtResponse = oAuth2AuthService.authenticateOAuth2(code, codeVerifier, provider);

        return ResponseEntity.ok()
                .header("Set-Cookie", cookieService.createCookie("access_token", jwtResponse.getAccessToken(), 15 * 60))
                .header("Set-Cookie", cookieService.createCookie("refresh_token", jwtResponse.getRefreshToken(), 7 * 24 * 60 * 60))
                .body(jwtResponse);
    }
}
