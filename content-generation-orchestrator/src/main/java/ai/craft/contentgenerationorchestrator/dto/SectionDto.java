package ai.craft.contentgenerationorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SectionDto {
    private String title;
    private String content;           // основной текст (появляется позже)
    private List<String> contentHints; // подсказки для генерации

    public SectionDto(String title, String content) {
        this.title = title;
        this.content = content;
        this.contentHints = new ArrayList<>();
    }
}
