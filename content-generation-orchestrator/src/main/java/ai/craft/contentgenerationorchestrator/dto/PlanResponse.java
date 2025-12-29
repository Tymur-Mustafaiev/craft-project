package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// Ответ: детальный план из подпунктов
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanResponse {
    private String sectionTitle;
    private List<PlanItemDto> items;
}
