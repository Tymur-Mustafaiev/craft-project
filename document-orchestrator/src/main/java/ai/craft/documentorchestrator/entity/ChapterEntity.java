package ai.craft.documentorchestrator.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "chapters",
        indexes = @Index(name = "idx_chapter_ord", columnList = "ord"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChapterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ord")
    private Integer ord;

    @Column(nullable = false)
    private String title;

    @Lob
    @Column
    private String content;

    @Lob
    @Column
    private String conclusion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @JsonIgnore
    private DocumentEntity document;

    @OneToMany(mappedBy = "chapter", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderColumn(name = "ord")
    @BatchSize(size = 50)
    @Builder.Default
    private List<SectionEntity> sections = new ArrayList<>();
}
