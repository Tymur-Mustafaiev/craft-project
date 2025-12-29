package ai.craft.documentorchestrator.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "section_content_hints")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SectionContentHintEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hint", nullable = false)
    private String hint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    @JsonIgnore
    private SectionEntity section;
}
