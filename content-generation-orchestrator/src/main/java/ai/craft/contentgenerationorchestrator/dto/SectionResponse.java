package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionResponse {
    private String sectionTitle;        // Заголовок секции
    private String content;             // Сгенерированный текст секции
    private List<String> references;    // Источники (["Автор, Название, Год, URL", ...])
}
