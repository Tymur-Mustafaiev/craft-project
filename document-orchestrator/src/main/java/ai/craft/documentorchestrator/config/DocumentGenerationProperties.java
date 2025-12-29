package ai.craft.documentorchestrator.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

/**
 * Configuration properties for document generation settings.
 * Allows tuning concurrency, timeouts, and per-document-type parameters.
 */
@Data
@Component
@ConfigurationProperties(prefix = "document.generation")
public class DocumentGenerationProperties {

    /**
     * Type-specific configuration (e.g. SCIENTIFIC, TECHNICAL, ESSAY)
     */
    private Map<String, DocumentTypeConfig> types;

    /**
     * Global concurrency settings (can be overridden per document type)
     */
    private Integer chapterConcurrency = 4;
    private Integer sectionConcurrency = 4;
    private Integer planPointConcurrency = 4;

    /**
     * Generation parameters
     */
    private Integer wordsPerPoint = 50;
    private Duration callTimeout = Duration.ofSeconds(600);

    @Data
    public static class DocumentTypeConfig {
        private String description;

        /**
         * Text size constraints
         */
        private int minWordsPerSection;
        private int minCharsPerSection;

        /**
         * Whether to flatten chapters into one continuous text
         */
        private boolean flattenChapters;

        /**
         * Optional concurrency overrides for this document type
         */
        private Integer chapterConcurrency;
        private Integer sectionConcurrency;

        /**
         * Language-specific prompts for this document type
         */
        private Map<String, LanguagePrompts> prompts;

        private Integer maxIterations = 3;
    }

    @Data
    public static class LanguagePrompts {
        private String section;
        private String introduction;
        private String conclusion;
    }
}
