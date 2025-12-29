package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExpandPointRequest {
    private String documentTitle;
    private String sectionTitle;
    private String pointTitle;
    private String brief;
    private int targetWords; // напр., 200–300 на подпункт
}
