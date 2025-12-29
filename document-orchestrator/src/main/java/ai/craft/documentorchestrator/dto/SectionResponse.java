package ai.craft.documentorchestrator.dto;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionResponse {
    private String sectionTitle; // Заголовок секции
    private String content;      // Сгенерированный и отредактированный текст
    private List<String> references;
}