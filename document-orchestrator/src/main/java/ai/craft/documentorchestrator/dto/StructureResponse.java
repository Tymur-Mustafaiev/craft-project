package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StructureResponse {
    private String title;
    private String introduction;      // Введение
    private List<ChapterDto> chapters;
    private String conclusion;        // Заключение
    private List<String> references;  // Литература
}



