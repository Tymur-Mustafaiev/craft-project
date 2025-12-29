package ai.craft.contentgenerationorchestrator.util;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public final class JsonExtractor {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(JsonParser.Feature.ALLOW_SINGLE_QUOTES, true)
            .configure(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES, true)
            .configure(JsonParser.Feature.ALLOW_COMMENTS, true)
            .configure(JsonParser.Feature.ALLOW_TRAILING_COMMA, true);

    // Matches code blocks like ```json { ... } ```
    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile(
            "```(?:json|JSON)?\\s*(\\{[\\s\\S]*?\\}|\\[[\\s\\S]*?\\])\\s*```",
            Pattern.MULTILINE
    );

    // Matches the first {...} or [...] JSON block in any text
    private static final Pattern JSON_PATTERN = Pattern.compile(
            "(\\{[\\s\\S]*\\}|\\[[\\s\\S]*\\])",
            Pattern.MULTILINE
    );

    private JsonExtractor() {}

    /**
     * Extracts and attempts to correct JSON from an arbitrary model response.
     * Uses multiple fallback and cleaning mechanisms for robustness.
     *
     * @param response raw LLM output (possibly containing text, code blocks, etc.)
     * @return parsed JsonNode or throws an exception if impossible to recover
     */
    public static JsonNode extractAndFixJson(String response) {
        if (response == null || response.isBlank()) {
            throw new IllegalArgumentException("LLM response is empty or null");
        }

        log.debug("💬 Raw LLM response:\n{}", response);

        // Step 1: Extract JSON text
        String json = extractJsonBlock(response);
        log.debug("🟢 Extracted JSON candidate (length={}):\n{}", json.length(), json);

        // Step 2: Try parsing directly
        JsonNode node = tryParse(json);
        if (node != null) return node;

        // Step 3: Try cleaned version
        json = fixJsonStructure(json);
        log.debug("🧩 Fixed JSON structure, retrying parse...");
        node = tryParse(json);
        if (node != null) return node;

        // Step 4: Try deep sanitization (escape control chars, unclosed quotes)
        json = sanitizeJson(json);
        log.debug("🧼 Sanitized JSON content, retrying parse...");
        node = tryParse(json);
        if (node != null) return node;

        // Step 5: Give up
        log.error("❌ All parsing attempts failed. Returning null.");
        throw new RuntimeException("Failed to extract valid JSON after multiple recovery attempts.");
    }

    /**
     * Extracts the most likely JSON block (preferring ```json code blocks``` if available).
     */
    private static String extractJsonBlock(String text) {
        Matcher matcher = CODE_BLOCK_PATTERN.matcher(text);
        if (matcher.find()) {
            log.debug("📦 Found JSON code block");
            return matcher.group(1).trim();
        }

        matcher = JSON_PATTERN.matcher(text);
        if (matcher.find()) {
            log.debug("📦 Found loose JSON structure");
            return matcher.group(1).trim();
        }

        log.error("⚠️ No JSON block detected in text.");
        throw new IllegalArgumentException("No JSON structure found in response.");
    }

    /**
     * Tries to parse JSON safely, returning null on failure (instead of throwing).
     */
    private static JsonNode tryParse(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            log.debug("⚠️ Failed to parse JSON: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Attempts to fix common structural issues (unbalanced braces, trailing commas).
     */
    private static String fixJsonStructure(String json) {
        if (json == null) return null;

        String fixed = json
                // Remove trailing commas before closing braces/brackets
                .replaceAll(",\\s*([}\\]])", "$1")
                // Replace smart quotes with standard ones
                .replace('“', '"')
                .replace('”', '"')
                .replace('‘', '\'')
                .replace('’', '\'')
                // Remove invisible control characters
                .replaceAll("[\\u0000-\\u001F]", "");

        // Ensure balanced brackets/braces
        fixed = balanceBrackets(fixed, '{', '}');
        fixed = balanceBrackets(fixed, '[', ']');

        return fixed.trim();
    }

    /**
     * Escapes control symbols and ensures valid UTF-8 characters.
     */
    private static String sanitizeJson(String json) {
        if (json == null) return null;

        return json
                .replaceAll("[^\\x09\\x0A\\x0D\\x20-\\x7E\\p{L}\\p{N}\\p{P}\\p{Z}]", "")
                .replaceAll("(\\w)\\s*:(?!//)", "\"$1\":") // quote keys if unquoted
                .replaceAll("'([^']*)'", "\"$1\"");       // convert single quotes to double
    }

    /**
     * Balances the number of open/close brackets.
     */
    private static String balanceBrackets(String text, char open, char close) {
        long opens = text.chars().filter(c -> c == open).count();
        long closes = text.chars().filter(c -> c == close).count();

        StringBuilder sb = new StringBuilder(text);
        while (closes < opens) {
            sb.append(close);
            closes++;
        }
        return sb.toString();
    }
}
