package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanItemDto {
    private String title;   // заголовок подпункта
    private String brief;   // 1–2 предложения о чём будет подпункт
}
