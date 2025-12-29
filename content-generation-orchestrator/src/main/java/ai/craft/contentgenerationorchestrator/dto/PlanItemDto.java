package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Элемент плана (подпункт)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanItemDto {
    private String title;
    private String description;
}
