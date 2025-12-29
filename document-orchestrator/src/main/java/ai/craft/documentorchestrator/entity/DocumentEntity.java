package ai.craft.documentorchestrator.entity;

import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@NamedEntityGraph(
        name = "document-with-all-relations",
        attributeNodes = {
                @NamedAttributeNode(value = "chapters", subgraph = "chapters-subgraph")
        },
        subgraphs = {
                @NamedSubgraph(
                        name = "chapters-subgraph",
                        attributeNodes = {
                                @NamedAttributeNode(value = "sections", subgraph = "sections-subgraph")
                        }
                ),
                @NamedSubgraph(
                        name = "sections-subgraph",
                        attributeNodes = {
                                @NamedAttributeNode("contentHints"),
                                @NamedAttributeNode("references")
                        }
                )
        }
)

@Entity
@Table(name = "documents",
        indexes = {
                @Index(name = "idx_document_status", columnList = "status"),
                @Index(name = "idx_document_type", columnList = "type")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(nullable = false)
    private String topic;

    @Lob
    private String introduction;

    @Lob
    private String conclusion;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private DocumentType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private DocumentStatus status;

    // Для больших файлов лучше хранить ссылки на внешнее хранилище
    @Column(name = "docx_file_name")
    private String docxFileName;

    @Column(name = "pdf_file_name")
    private String pdfFileName;

    @CreationTimestamp
    @Column(updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderColumn(name = "ord")
    @BatchSize(size = 50)
    @Builder.Default
    private List<ChapterEntity> chapters = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @JsonIgnore
    private UserEntity user;

}
