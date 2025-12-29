package ai.craft.contentgenerationorchestrator.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StructureResponse {
    private String title;
    private String introduction;
    private List<ChapterDto> chapters;
    private String conclusion;
    private List<String> references;
}
