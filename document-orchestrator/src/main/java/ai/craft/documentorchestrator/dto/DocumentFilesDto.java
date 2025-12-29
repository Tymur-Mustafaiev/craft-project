package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentFilesDto {
    private Long id;
    private String docxFileName;
    private String pdfFileName;
}
