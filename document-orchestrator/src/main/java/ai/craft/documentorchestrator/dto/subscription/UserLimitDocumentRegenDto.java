package ai.craft.documentorchestrator.dto.subscription;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserLimitDocumentRegenDto {
    private Long userId;
    private Integer documentRegen;
}