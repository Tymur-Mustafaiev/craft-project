package ai.craft.documentorchestrator.service.strategy;

import ai.craft.documentorchestrator.enums.DocumentType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class DocumentGenerationStrategyFactory {

    private final Map<String, DocumentGenerationStrategy> strategies;

    public DocumentGenerationStrategy getStrategy(DocumentType type) {
        if (type == null) {
            throw new IllegalArgumentException("Document type must not be null");
        }

        return strategies.getOrDefault(type.name(), strategies.get("TEXT"));
    }
}
