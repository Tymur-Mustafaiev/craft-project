package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionPlanRequest {
    private String documentTitle;
    private String sectionTitle;
    private int targetPoints;
}
