package ai.craft.documentorchestrator.repository;


import ai.craft.documentorchestrator.entity.ChapterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ChapterRepository extends JpaRepository<ChapterEntity, Long> {

    List<ChapterEntity> findByDocumentIdOrderByOrdAsc(Long documentId);
}
