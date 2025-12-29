package ai.craft.documentorchestrator.service;

import com.optimaize.langdetect.LanguageDetector;
import com.optimaize.langdetect.LanguageDetectorBuilder;
import com.optimaize.langdetect.i18n.LdLocale;
import com.optimaize.langdetect.ngram.NgramExtractors;
import com.optimaize.langdetect.profiles.LanguageProfile;
import com.optimaize.langdetect.profiles.LanguageProfileReader;
import com.optimaize.langdetect.text.CommonTextObjectFactories;
import com.optimaize.langdetect.text.TextObjectFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Advanced language detection using Optimaize (supports 50+ languages).
 * Handles mixed-language text and logs confidence.
 */
@Service
@Slf4j
public class LanguageDetectionService {

    private static volatile List<LanguageProfile> CACHED_PROFILES;
    private final LanguageDetector detector;
    private final TextObjectFactory textObjectFactory = CommonTextObjectFactories.forDetectingOnLargeText();

    public LanguageDetectionService() {
        try {
            if (CACHED_PROFILES == null) {
                synchronized (LanguageDetectionService.class) {
                    if (CACHED_PROFILES == null) {
                        log.info("🧠 Loading language profiles...");
                        CACHED_PROFILES = new LanguageProfileReader().readAllBuiltIn();
                        log.info("✅ Loaded {} language profiles", CACHED_PROFILES.size());
                    }
                }
            }
            this.detector = LanguageDetectorBuilder.create(NgramExtractors.standard())
                    .withProfiles(CACHED_PROFILES)
                    .build();
        } catch (IOException e) {
            throw new RuntimeException("Failed to initialize language detector", e);
        }
    }

    /**
     * Detects the most likely language of the given text.
     * @return ISO 639-1 language code (e.g. "ru", "uk", "en").
     */
    public String detectLanguage(String text) {
        if (text == null || text.isBlank()) {
            log.warn("⚠️ Empty text — defaulting to 'ru'");
            return "ru";
        }

        var textObject = textObjectFactory.forText(text.trim());
        Optional<LdLocale> result = Optional.ofNullable(detector.detect(textObject).orNull()); // fix for Guava Optional

        if (result.isPresent()) {
            String lang = result.get().getLanguage();

            // Try to detect mixed-language text (e.g., Russian + Ukrainian)
            var probabilities = detector.getProbabilities(textObject);
            if (probabilities.size() > 1 && probabilities.getFirst().getProbability() < 0.75) {
                log.info("⚠️ Mixed-language text detected: {}", probabilities);
            } else {
                log.info("🔹 Detected language: {} (confidence = {:.2f})",
                        lang, probabilities.getFirst().getProbability());
            }

            return lang;
        }

        log.info("⚠️ Could not confidently detect language, defaulting to 'ru'");
        return "ru";
    }
}
