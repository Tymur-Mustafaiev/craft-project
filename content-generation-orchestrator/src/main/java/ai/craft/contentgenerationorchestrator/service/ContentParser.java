package ai.craft.contentgenerationorchestrator.service;

import ai.craft.contentgenerationorchestrator.enums.DocumentType;

public interface ContentParser<T> {
    T parse(String raw, DocumentType type);
}