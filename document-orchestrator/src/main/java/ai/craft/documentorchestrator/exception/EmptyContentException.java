package ai.craft.documentorchestrator.exception;

public class EmptyContentException extends RuntimeException {
    public EmptyContentException(String message) {
        super(message);
    }
}