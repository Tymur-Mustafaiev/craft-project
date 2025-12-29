package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionRequest {
    private String documentTitle; // Заголовок документа
    private String sectionTitle;  // Заголовок секции
    private String context;       // Подсказки (content_hints), объединённые в строку
}