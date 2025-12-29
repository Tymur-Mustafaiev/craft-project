package ai.craft.documentorchestrator.service;

import ai.craft.documentorchestrator.dto.SectionDto;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.entity.*;
import ai.craft.documentorchestrator.enums.DocumentStatus;
import ai.craft.documentorchestrator.exception.DocumentNotFoundException;
import ai.craft.documentorchestrator.repository.DocumentRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class PersistenceService {

    private final DocumentRepository documentRepository;

    /**
     * Возвращает только название (тему) документа по его ID.
     * Это более легкий запрос, чем getDocumentById, так как не требует загрузки
     * связанных коллекций.
     */
    @Transactional(readOnly = true)
    public Mono<String> getDocumentTitleById(Long documentId) {
        return Mono.fromCallable(() -> {
            if (documentId == null) {
                throw new DocumentNotFoundException("Document ID is null");
            }

            // Используем стандартный findById, так как нам нужно только поле 'topic'
            // из самой сущности DocumentEntity.
            // Загружать все связи через findWithAllRelations здесь избыточно.
            DocumentEntity doc = documentRepository.findById(documentId)
                    .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));

            // Судя по методу persistStructure, заголовок хранится в поле 'topic'
            return doc.getTopic();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ---------------- Поиск секции ----------------
    @Transactional(readOnly = true)
    public Mono<SectionDto> findSectionByDocumentIdAndTitle(Long documentId, String sectionTitle) {
        return Mono.fromCallable(() -> {
            if (documentId == null || sectionTitle == null) {
                throw new DocumentNotFoundException("Invalid parameters");
            }

            var doc = documentRepository.findWithAllRelations(documentId)
                    .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));

            return doc.getChapters().stream()
                    .flatMap(ch -> ch.getSections().stream())
                    .filter(s -> sectionTitle.equalsIgnoreCase(s.getTitle()))
                    .findFirst()
                    .map(s -> {
                        SectionDto dto = new SectionDto();
                        dto.setTitle(s.getTitle());
                        dto.setContent(s.getContent());
                        dto.setContentHints(
                                s.getContentHints() != null
                                        ? s.getContentHints().stream()
                                        .map(SectionContentHintEntity::getHint)
                                        .collect(Collectors.toCollection(ArrayList::new))
                                        : new ArrayList<>()
                        );
                        return dto;
                    })
                    .orElseThrow(() ->
                            new DocumentNotFoundException("Section not found: " + sectionTitle));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ---------------- Получение документа ----------------
// Ваш сервис/контроллер метод
    @Transactional(readOnly = true)
    public Mono<DocumentEntity> getDocumentById(Long id) {
        return Mono.fromCallable(() -> documentRepository
                .findWithAllRelations(id)
                .orElseThrow(() -> new EntityNotFoundException("Document not found with id " + id))).subscribeOn(Schedulers.boundedElastic());
    }


    // ---------------- Сохранение расширенной секции ----------------
    /**
     * Сохраняет секцию в отдельной транзакции.
     * Если сохранение упадёт — откатится только эта транзакция и исключение пробросится наверх.
     * Оркестратор решает финальную судьбу документа.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveExpandedSectionTx(Long documentId, SectionDto sectionDto) {
        if (sectionDto == null || sectionDto.getTitle() == null) {
            throw new DocumentNotFoundException("Invalid section data");
        }

        DocumentEntity doc = documentRepository.findWithAllRelations(documentId)
                .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));

        ChapterEntity chapter = null;
        SectionEntity section = null;

        // 🔍 Поиск существующего раздела по заголовку
        for (ChapterEntity ch : doc.getChapters()) {
            var found = ch.getSections().stream()
                    .filter(s -> s.getTitle() != null &&
                            s.getTitle().equalsIgnoreCase(sectionDto.getTitle().trim()))
                    .findFirst();

            if (found.isPresent()) {
                chapter = ch;
                section = found.get();
                break;
            }
        }

        // 📘 Если раздел не найден — создаём новый
        if (section == null) {
            if (doc.getChapters().isEmpty()) {
                chapter = ChapterEntity.builder()
                        .title("Chapter 1")
                        .content("")
                        .conclusion("")
                        .ord(0)
                        .sections(new ArrayList<>())
                        .document(doc)
                        .build();
                doc.getChapters().add(chapter);
            } else {
                chapter = doc.getChapters().getFirst();
            }

            section = SectionEntity.builder()
                    .chapter(chapter)
                    .ord(chapter.getSections().size())
                    .title(sectionDto.getTitle().trim())
                    .content(sectionDto.getContent())
                    .contentHints(new ArrayList<>())
                    .references(new ArrayList<>())
                    .build();

            chapter.getSections().add(section);
        } else {
            // 📝 Обновляем существующую секцию
            section.setTitle(sectionDto.getTitle().trim());
            if (sectionDto.getContent() != null && !sectionDto.getContent().isBlank()) {
                section.setContent(sectionDto.getContent());
            }
        }

        // 💡 Обновление контент-хинтов
        if (section.getContentHints() == null) {
            section.setContentHints(new ArrayList<>());
        } else {
            section.getContentHints().clear();
        }

        if (sectionDto.getContentHints() != null && !sectionDto.getContentHints().isEmpty()) {
            SectionEntity finalSection = section;
            List<SectionContentHintEntity> updatedHints = sectionDto.getContentHints().stream()
                    .map(hint -> SectionContentHintEntity.builder()
                            .hint(hint)
                            .section(finalSection)
                            .build())
                    .collect(Collectors.toCollection(ArrayList::new));
            section.getContentHints().addAll(updatedHints);
        }

        // 🔗 Обновление ссылок секции
        if (section.getReferences() == null) {
            section.setReferences(new ArrayList<>());
        } else {
            section.getReferences().clear();
        }

        if (sectionDto.getReferences() != null && !sectionDto.getReferences().isEmpty()) {
            SectionEntity finalSection = section;
            List<SectionReferenceEntity> updatedRefs = sectionDto.getReferences().stream()
                    .map(ref -> SectionReferenceEntity.builder()
                            .reference(ref)
                            .section(finalSection)
                            .build())
                    .collect(Collectors.toCollection(ArrayList::new));
            section.getReferences().addAll(updatedRefs);
        }

        // 💾 Сохраняем документ
        documentRepository.save(doc);
        log.info("💾 Section '{}' saved/updated for document {}", sectionDto.getTitle(), documentId);
    }



    /**
     * Реактивный обёртка для сохранения секции:
     * выполняет метод saveExpandedSectionTx в отдельном REQUIRES_NEW транзакционном контексте.
     */
    public Mono<Void> saveExpandedSection(Long documentId, SectionDto sectionDto) {
        return Mono.fromRunnable(() -> saveExpandedSectionTx(documentId, sectionDto))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    // ---------------- Сохранение документа ----------------
    public Mono<DocumentEntity> saveDocumentEntity(DocumentEntity entity) {
        return Mono.fromCallable(() -> {
            DocumentEntity saved = documentRepository.saveAndFlush(entity);
            log.info("💾 DocumentEntity saved: id={}, status={}",
                    saved.getId(), saved.getStatus());
            return saved;
        }).subscribeOn(Schedulers.boundedElastic());
    }


    // ---------------- Обновление статуса ----------------
    /**
     * Обновление статуса выполняется в отдельной транзакции — безопасно вызывать из оркестратора.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Mono<Void> updateStatus(Long documentId, DocumentStatus status) {
        return Mono.fromCallable(() -> {
            DocumentEntity doc = documentRepository.findWithAllRelations(documentId)
                    .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));

            doc.setStatus(status);
            documentRepository.save(doc);
            log.info("🔄 Updated status for document {}: {}", documentId, status);
            return null;
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }


    // ---------------- Сохранение вступления и заключения ----------------
    /**
     * Сохраняет или обновляет вступление и заключение документа.
     * Если документ не найден — выбрасывает DocumentNotFoundException.
     * Работает в отдельной транзакции.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveIntroductionAndConclusionTx(Long documentId, String introduction, String conclusion) {
        if (documentId == null) {
            throw new DocumentNotFoundException("Invalid document ID");
        }

        DocumentEntity doc = documentRepository.findWithAllRelations(documentId)
                .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));

        // Вступление и заключение хранятся в самой сущности документа
        if (introduction != null && !introduction.isBlank()) {
            doc.setIntroduction(introduction.trim());
        }
        if (conclusion != null && !conclusion.isBlank()) {
            doc.setConclusion(conclusion.trim());
        }

        documentRepository.save(doc);
        log.info("💾 Saved introduction and conclusion for document {}", documentId);
    }

    /**
     * Реактивная обёртка для сохранения вступления и заключения.
     * Выполняет сохранение в отдельном транзакционном контексте (REQUIRES_NEW).
     */
    public Mono<Void> saveIntroductionAndConclusion(Long documentId, String introduction, String conclusion) {
        return Mono.fromRunnable(() -> saveIntroductionAndConclusionTx(documentId, introduction, conclusion))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }


// ---------------- Сохранение сгенерированного содержимого главы ----------------
    /**
     * Сохраняет или обновляет главу (ChapterEntity) документа, добавляя/обновляя контент и заключение.
     * Работает в отдельной транзакции (REQUIRES_NEW), чтобы изоляция была как при генерации секций.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveGeneratedChapterContentTx(Long documentId, String chapterTitle, String content, String conclusion) {
        if (documentId == null) {
            throw new DocumentNotFoundException("Invalid document ID");
        }
        if (chapterTitle == null || chapterTitle.isBlank()) {
            throw new IllegalArgumentException("Chapter title cannot be null or blank");
        }

        DocumentEntity doc = documentRepository.findWithAllRelations(documentId)
                .orElseThrow(() -> new DocumentNotFoundException("Document not found: " + documentId));

        // Находим существующую главу по названию (игнорируя регистр)
        Optional<ChapterEntity> existingChapterOpt = doc.getChapters().stream()
                .filter(ch -> ch.getTitle() != null && ch.getTitle().equalsIgnoreCase(chapterTitle.trim()))
                .findFirst();

        ChapterEntity chapter;
        if (existingChapterOpt.isPresent()) {
            chapter = existingChapterOpt.get();
        } else {
            // Если глава не найдена, создаём новую
            chapter = ChapterEntity.builder()
                    .title(chapterTitle.trim())
                    .ord(doc.getChapters().size())
                    .document(doc)
                    .sections(new ArrayList<>())
                    .build();
            doc.getChapters().add(chapter);
            log.info("🆕 Created new chapter '{}' for document {}", chapterTitle, documentId);
        }

        // Обновляем контент и заключение главы
        if (content != null && !content.isBlank()) {
            chapter.setContent(content.trim());
        }
        if (conclusion != null && !conclusion.isBlank()) {
            chapter.setConclusion(conclusion.trim());
        }

        // Сохраняем документ с обновлённой главой
        documentRepository.save(doc);
        log.info("💾 Chapter '{}' saved/updated for document {}", chapterTitle, documentId);
    }

    /**
     * Реактивная обёртка для сохранения главы с контентом и заключением.
     * Выполняет сохранение в отдельном REQUIRES_NEW транзакционном контексте.
     */
    public Mono<Void> saveGeneratedChapterContent(Long documentId, String chapterTitle, String content, String conclusion) {
        return Mono.fromRunnable(() -> saveGeneratedChapterContentTx(documentId, chapterTitle, content, conclusion))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

}
