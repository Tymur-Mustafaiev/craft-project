package ai.craft.documentorchestrator.controller;

import ai.craft.documentorchestrator.service.DocumentRecoveryService;
import ai.craft.documentorchestrator.service.security.TokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
@Slf4j
public class DocumentRecoveryController {

    private final DocumentRecoveryService recoveryService;
    private final TokenService tokenService;

    @PostMapping("/{documentId}/recover")
    public Mono<ResponseEntity<String>> recoverDocument(@PathVariable Long documentId,
                                                        HttpServletRequest request) {
        Mono<Long> currentUserMono = Mono.fromCallable(() -> tokenService.getUserIdFromRequest(request));
        return currentUserMono
                .flatMap(userId -> recoveryService.recoverDocument(documentId, userId)
                        .subscribeOn(Schedulers.boundedElastic())
                        .then(Mono.just(ResponseEntity.ok("🪶 Document recovery started for id=" + documentId)))
                )
                .onErrorResume(e -> {
                    log.error("❌ Error starting recovery for document {}: {}", documentId, e.getMessage());
                    if (e instanceof org.springframework.web.server.ResponseStatusException ex) {
                        return Mono.just(ResponseEntity.status(ex.getStatusCode()).body(ex.getReason()));
                    }
                    return Mono.just(ResponseEntity.status(500).body("Internal server error: " + e.getMessage()));
                });

    }
}
