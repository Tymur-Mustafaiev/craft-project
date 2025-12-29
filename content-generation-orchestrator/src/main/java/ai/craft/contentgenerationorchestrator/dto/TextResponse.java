package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Универсальный текстовый ответ
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TextResponse {
    private String text;
}

