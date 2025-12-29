package ai.craft.documentorchestrator.dto.subscription;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserLimitDocumentGenDto {
    private Long userId;
    private Integer documentGen;
}