package ai.craft.contentgenerationorchestrator.exception;

public class InvalidGenerationResponseException extends RuntimeException {
    public InvalidGenerationResponseException(String message) {
        super(message);
    }

    public InvalidGenerationResponseException(String message, Exception e) {
        super(message, e);
    }
}