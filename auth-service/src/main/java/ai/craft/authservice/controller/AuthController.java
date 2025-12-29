package ai.craft.authservice.controller;

import ai.craft.authservice.dto.JwtAuthResponse;
import ai.craft.authservice.dto.LoginRequest;
import ai.craft.authservice.dto.RegisterRequest;
import ai.craft.authservice.exception.EmailAlreadyTakenException;
import ai.craft.authservice.exception.InvalidVerificationCodeException;
import ai.craft.authservice.exception.UserAlreadyPendingConfirmationException;
import ai.craft.authservice.exception.UserNotFoundAfterVerificationException;
import ai.craft.authservice.security.AuthService;
import ai.craft.authservice.security.JwtTokenProvider;
import ai.craft.authservice.security.RefreshTokenService;
import ai.craft.authservice.service.CookieService;
import ai.craft.authservice.service.TwoFactorAuthService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final TwoFactorAuthService twoFactorAuthService;
    private final CookieService cookieService;

    public AuthController(AuthService authService,
                          JwtTokenProvider jwtTokenProvider,
                          RefreshTokenService refreshTokenService,
                          TwoFactorAuthService twoFactorAuthService,
                          CookieService cookieService) {
        this.authService = authService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenService = refreshTokenService;
        this.twoFactorAuthService = twoFactorAuthService;
        this.cookieService = cookieService;
    }

    // ---------------------- REGISTER ----------------------
    @PostMapping("/register")
    public ResponseEntity<UUID> register(@Valid @RequestBody RegisterRequest registerRequest) {
        try {
            UUID verificationId = authService.register(registerRequest);
            return new ResponseEntity<>(verificationId, HttpStatus.ACCEPTED);
        } catch (EmailAlreadyTakenException | UserAlreadyPendingConfirmationException e) {
            logger.warn("Registration failed: {}", e.getMessage());
            return new ResponseEntity<>(null, HttpStatus.CONFLICT);
        } catch (Exception e) {
            logger.error("Unexpected error during registration for contact: {}", registerRequest.getContact(), e);
            return new ResponseEntity<>(null, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // ---------------------- LOGIN ----------------------
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest loginRequest) {
        try {
            Object response = authService.authenticate(loginRequest);

            if (response instanceof UUID verificationId) {
                return ResponseEntity.ok(Map.of(
                        "verificationId", verificationId.toString(),
                        "message", "Two-factor authentication required. Please verify your contact."
                ));
            } else if (response instanceof JwtAuthResponse jwtResponse) {
                return ResponseEntity.ok()
                        .header("Set-Cookie", cookieService.createCookie("access_token", jwtResponse.getAccessToken(), 15 * 60))
                        .header("Set-Cookie", cookieService.createCookie("refresh_token", jwtResponse.getRefreshToken(), 7 * 24 * 60 * 60))
                        .body(Map.of("message", "Login successful"));
            } else {
                return ResponseEntity.badRequest().body("Unknown response type from authentication.");
            }

        } catch (DisabledException | LockedException e) {
            logger.warn("Login failed: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
        } catch (BadCredentialsException e) {
            logger.warn("Invalid credentials: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error during login for contact: {}", loginRequest.getContact(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("An internal server error occurred during login.");
        }
    }

    // ---------------------- 2FA VERIFY ----------------------
    @PostMapping("/two-factor/verify/{verificationId}")
    public ResponseEntity<?> verifyTwoFactorCode(@PathVariable UUID verificationId,
                                                 @RequestParam("code") String code) {
        try {
            JwtAuthResponse jwtResponse = authService.verifyTwoFactorCode(verificationId, code);

            return ResponseEntity.ok()
                    .header("Set-Cookie", cookieService.createCookie("access_token", jwtResponse.getAccessToken(), 15 * 60))
                    .header("Set-Cookie", cookieService.createCookie("refresh_token", jwtResponse.getRefreshToken(), 7 * 24 * 60 * 60))
                    .body(Map.of("message", "Verification successful"));
        } catch (InvalidVerificationCodeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (UserNotFoundAfterVerificationException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (IOException | NoSuchAlgorithmException | InvalidKeySpecException e) {
            logger.error("Error during token generation after 2FA verification", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Internal server error");
        }
    }

    // ---------------------- 2FA RESEND ----------------------
    @PostMapping("/two-factor/resend/{verificationId}")
    public ResponseEntity<?> resendCode(@PathVariable UUID verificationId,
                                        @RequestParam(value = "expirationMinutes", defaultValue = "10") int expirationMinutes) {
        try {
            UUID newVerificationId = twoFactorAuthService.resendCode(verificationId, expirationMinutes);
            return ResponseEntity.ok(Map.of(
                    "newVerificationId", newVerificationId.toString(),
                    "message", "New verification code sent."
            ));
        } catch (InvalidVerificationCodeException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error during resend for verificationId {}: {}", verificationId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("An internal server error occurred during resend.");
        }
    }

    // ---------------------- REFRESH ----------------------
    @PostMapping("/refresh")
    public ResponseEntity<?> refreshTokens(@CookieValue(name = "refresh_token", required = false) String refreshToken)
            throws IOException, NoSuchAlgorithmException, InvalidKeySpecException {
        if (refreshToken == null || refreshToken.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Missing refresh token cookie");
        }

        JwtAuthResponse response = refreshTokenService.refreshTokens(refreshToken);
        return ResponseEntity.ok()
                .header("Set-Cookie", cookieService.createCookie("access_token", response.getAccessToken(), 15 * 60))
                .body(Map.of("message", "Access token refreshed"));
    }

    // ---------------------- LOGOUT ----------------------
    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return ResponseEntity.ok()
                .header("Set-Cookie", cookieService.clearCookie("access_token"))
                .header("Set-Cookie", cookieService.clearCookie("refresh_token"))
                .body(Map.of("message", "Logged out successfully"));
    }

    // ---------------------- JWKS ----------------------
    @GetMapping("/jwks")
    public ResponseEntity<Map<String, Object>> getJwks() {
        return ResponseEntity.ok(jwtTokenProvider.getJwkSet().toJSONObject());
    }
}
