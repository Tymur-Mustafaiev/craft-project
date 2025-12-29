package ai.craft.contentgenerationorchestrator.exception;

/**
 * Thrown when the LLM (Gemini) returns an empty or unparseable content.
 * This allows the orchestrator to distinguish between a true empty response
 * and a successful but meaningless one.
 */
public class EmptyContentException extends RuntimeException {

    public EmptyContentException() {
        super("Generated content is empty or could not be parsed.");
    }

    public EmptyContentException(String message) {
        super(message);
    }

    public EmptyContentException(String message, Throwable cause) {
        super(message, cause);
    }
}
