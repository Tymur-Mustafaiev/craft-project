package ai.craft.geminiservice.service;

import ai.craft.geminiservice.dto.internal.GeminiFile;
import ai.craft.geminiservice.dto.internal.GeminiResponse;
import com.google.common.collect.ImmutableList;
import com.google.genai.Client;
import com.google.genai.ResponseStream;
import com.google.genai.types.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;

import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class GeminiService {

    private final Client geminiClient;
    private final GeminiResponseParser responseParser;

    @Value("${gemini.model:gemini-2.5-flash}")
    private String model;

    @Value("${gemini.timeout:PT10M}")
    private Duration timeout;

    public Mono<GeminiResponse> generateContent(String prompt) {
        return Mono.fromCallable(() -> {
                    Instant start = Instant.now();
                    log.info("🧠 Sending request to Gemini [{} chars]...", prompt.length());

                    GenerateContentConfig config = GenerateContentConfig.builder()
                            .temperature(0.1f)
                            .topP(0.9f)
                            .maxOutputTokens(4096)
                            .responseMimeType("text/plain")
                            .tools(List.of(Tool.builder()
                                    .googleSearch(GoogleSearch.builder().build())
                                    .build()))
                            .build();

                    List<Content> contents = List.of(
                            Content.builder()
                                    .role("user")
                                    .parts(List.of(Part.fromText(prompt)))
                                    .build()
                    );

                    try (ResponseStream<GenerateContentResponse> responseStream =
                                 geminiClient.models.generateContentStream(model, contents, config)) {

                        GeminiResponse response = responseParser.parse(responseStream);

                        long duration = Duration.between(start, Instant.now()).toSeconds();
                        log.info("✅ Gemini responded in {} sec, {} chars", duration, response.getText().length());

                        return response;
                    }
                })
                .timeout(timeout)
                .subscribeOn(Schedulers.boundedElastic())
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(3))
                        .maxBackoff(Duration.ofSeconds(15))
                        .jitter(0.5)
                        .filter(this::isTransientError)
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()))
                .onErrorResume(e -> {
                    log.error("❌ Gemini API request failed", e);
                    return Mono.just(GeminiResponse.builder()
                            .error("Error calling Gemini API: " + e.getMessage())
                            .text("")
                            .relevantImageUrls(List.of())
                            .inlineFiles(List.of())
                            .build());
                });
    }

    private boolean isTransientError(Throwable e) {
        String msg = Optional.ofNullable(e.getMessage()).orElse("").toLowerCase();
        return e instanceof SocketTimeoutException
                || e instanceof ConnectException
                || msg.contains("timeout")
                || msg.contains("connection reset")
                || msg.contains("temporarily")
                || msg.contains("unavailable");
    }
}

