package ai.craft.contentgenerationorchestrator.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.Map;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidGenerationResponseException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidGenerationResponse(InvalidGenerationResponseException ex) {
        return Map.of("error", "Invalid LLM Response Format", "message", ex.getMessage());
    }
}