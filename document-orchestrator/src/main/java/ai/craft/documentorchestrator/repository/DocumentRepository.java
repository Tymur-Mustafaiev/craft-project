package ai.craft.documentorchestrator.repository;

import ai.craft.documentorchestrator.entity.DocumentEntity;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.enums.DocumentType;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<DocumentEntity, Long> {

    @NotNull
    @EntityGraph(value = "document-with-all-relations", type = EntityGraph.EntityGraphType.LOAD)
    Optional<DocumentEntity> findById(@NotNull Long id);

    default Optional<DocumentEntity> findWithAllRelations(Long id){
        return findById(id);
    }

    List<DocumentEntity> findAllByUserId(Long userId);

    List<DocumentEntity> findAllByUserIdAndDeletedFalse(Long userId);
}

