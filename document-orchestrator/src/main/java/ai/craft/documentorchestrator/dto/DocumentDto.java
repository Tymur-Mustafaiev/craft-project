package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentDto {
    private String title;
    private String introduction;
    private List<ChapterDto> chapters;
    private String conclusion;
    private List<String> references;
}

