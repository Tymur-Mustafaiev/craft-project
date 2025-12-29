package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExpandTextRequest {
    private String documentTitle;
    private String sectionTitle;
    private String currentText;
    private String requirements;
}

