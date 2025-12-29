package ai.craft.formattingservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChapterDto {
    private String title;
    private String content;
    private List<SectionDto> sections;
    private String conclusion;
}