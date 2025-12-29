package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Запрос на план раздела
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionPlanRequest {
    private String documentTitle;
    private String sectionTitle;
    private String language;
    private int targetPoints; // сколько подпунктов плана ожидаем (например, 5–7)
}
