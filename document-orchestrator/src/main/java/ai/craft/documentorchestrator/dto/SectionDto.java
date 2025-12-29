package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionDto {
    private String title;              // Заголовок секции
    private String content;            // Сгенерированный текст (изначально пустой)
    private List<String> contentHints; // Подсказки для генерации текста
    private List<String> references;

    public SectionDto(String title, String content) {
        this.title = title;
        this.content = content;
        this.contentHints = new ArrayList<>();
        this.references = new ArrayList<>();
    }
}

