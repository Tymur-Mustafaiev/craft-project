package ai.craft.documentorchestrator.util;

import ai.craft.documentorchestrator.dto.ChapterDto;
import ai.craft.documentorchestrator.dto.DocumentDto;
import ai.craft.documentorchestrator.dto.SectionDto;
import ai.craft.documentorchestrator.dto.StructureResponse;
import ai.craft.documentorchestrator.entity.*;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Component
public class DocumentMapper {

    /** DTO → Entity */
    public static DocumentEntity toEntity(DocumentDto dto) {
        if (dto == null) return null;

        DocumentEntity document = DocumentEntity.builder()
                .topic(dto.getTitle())  // title = topic
                .chapters(new ArrayList<>())
                .build();

        if (dto.getChapters() != null) {
            AtomicInteger chapterOrder = new AtomicInteger(0);

            for (ChapterDto chapterDto : dto.getChapters()) {
                ChapterEntity chapter = ChapterEntity.builder()
                        .ord(chapterOrder.incrementAndGet())
                        .title(chapterDto.getTitle())
                        .content(chapterDto.getContent())
                        .conclusion(chapterDto.getConclusion())
                        .document(document)
                        .sections(new ArrayList<>())
                        .build();

                if (chapterDto.getSections() != null) {
                    AtomicInteger sectionOrder = new AtomicInteger(0);

                    for (SectionDto sectionDto : chapterDto.getSections()) {
                        SectionEntity section = SectionEntity.builder()
                                .ord(sectionOrder.incrementAndGet())
                                .title(sectionDto.getTitle())
                                .content(sectionDto.getContent())
                                .contentHints(sectionDto.getContentHints() != null
                                        ? sectionDto.getContentHints().stream()
                                        .map(hint -> SectionContentHintEntity.builder()
                                                .hint(hint)
                                                .section(null) // ссылка на секцию добавится позже
                                                .build())
                                        .collect(Collectors.toList())
                                        : new ArrayList<>())
                                .chapter(chapter)
                                .build();

                        // Устанавливаем обратную связь для contentHints
                        section.getContentHints().forEach(h -> h.setSection(section));

                        chapter.getSections().add(section);
                    }
                }

                document.getChapters().add(chapter);
            }
        }

        return document;
    }

    public static DocumentEntity toEntity(StructureResponse structure) {
        if (structure == null) return null;

        DocumentDto dto = new DocumentDto();
        dto.setTitle(structure.getTitle());
        dto.setChapters(structure.getChapters());
        return toEntity(dto);
    }

    /** Entity → DTO */
    public static DocumentDto toDto(DocumentEntity entity) {
        if (entity == null) return null;

        DocumentDto dto = new DocumentDto();
        dto.setTitle(entity.getTopic());
        dto.setIntroduction(entity.getIntroduction());
        dto.setConclusion(entity.getConclusion());

        // Chapters
        if (entity.getChapters() != null) {
            List<ChapterDto> chapterDtos = entity.getChapters().stream()
                    .sorted(Comparator.comparingInt(ch -> Optional.ofNullable(ch.getOrd()).orElse(0)))
                    .map(chapter -> {
                        ChapterDto chapterDto = new ChapterDto();
                        chapterDto.setTitle(chapter.getTitle());
                        chapterDto.setContent(chapter.getContent());
                        chapterDto.setConclusion(chapter.getConclusion());

                        if (chapter.getSections() != null) {
                            List<SectionDto> sectionDtos = chapter.getSections().stream()
                                    .sorted(Comparator.comparingInt(sec -> Optional.ofNullable(sec.getOrd()).orElse(0)))
                                    .map(section -> {
                                        SectionDto sectionDto = new SectionDto();
                                        sectionDto.setTitle(section.getTitle());
                                        sectionDto.setContent(section.getContent());
                                        sectionDto.setContentHints(
                                                Optional.ofNullable(section.getContentHints())
                                                        .orElse(Collections.emptyList())
                                                        .stream()
                                                        .map(SectionContentHintEntity::getHint)
                                                        .toList()
                                        );
                                        // ссылки на уровне секции
                                        sectionDto.setReferences(
                                                Optional.ofNullable(section.getReferences())
                                                        .orElse(Collections.emptyList())
                                                        .stream()
                                                        .map(SectionReferenceEntity::getReference)
                                                        .toList()
                                        );
                                        return sectionDto;
                                    })
                                    .toList();
                            chapterDto.setSections(sectionDtos);
                        }

                        return chapterDto;
                    })
                    .toList();

            dto.setChapters(chapterDtos);
        }

        // Используем общий метод для извлечения ссылок
        dto.setReferences(extractReferencesFromSections(entity));

        return dto;
    }


    /**
     * Конвертирует DocumentEntity, полностью загруженный из БД (с помощью @NamedEntityGraph),
     * в StructureResponse DTO.
     */
    public static StructureResponse toStructureResponse(DocumentEntity entity) {
        if (entity == null) {
            return new StructureResponse();
        }

        // 1. Маппинг глав и секций
        List<ChapterDto> chapters = Optional.ofNullable(entity.getChapters())
                .orElse(Collections.emptyList())
                .stream()
                .sorted(Comparator.comparingInt(ch -> Optional.ofNullable(ch.getOrd()).orElse(0)))
                .map(DocumentMapper::toChapterDto)
                .collect(Collectors.toList());

        // 2. Извлечение всех ссылок через общий метод
        List<String> references = extractReferencesFromSections(entity);

        // 3. Сборка StructureResponse
        StructureResponse response = new StructureResponse();
        response.setTitle(entity.getTopic());
        response.setIntroduction(entity.getIntroduction());
        response.setConclusion(entity.getConclusion());
        response.setChapters(chapters);
        response.setReferences(references);

        return response;
    }


    /**
     * Универсальный метод для извлечения всех ссылок из секций документа
     * с сохранением порядка глав и секций.
     */
    private static List<String> extractReferencesFromSections(DocumentEntity entity) {
        return Optional.ofNullable(entity.getChapters())
                .orElse(Collections.emptyList())
                .stream()
                .sorted(Comparator.comparingInt(ch -> Optional.ofNullable(ch.getOrd()).orElse(0)))
                .flatMap(chapter -> Optional.ofNullable(chapter.getSections())
                        .orElse(Collections.emptyList())
                        .stream()
                        .sorted(Comparator.comparingInt(sec -> Optional.ofNullable(sec.getOrd()).orElse(0)))
                        .flatMap(section -> Optional.ofNullable(section.getReferences())
                                .orElse(Collections.emptyList())
                                .stream()
                                .map(SectionReferenceEntity::getReference))
                )
                .collect(Collectors.toList());
    }


    private static ChapterDto toChapterDto(ChapterEntity entity) {
        if (entity == null) {
            return null;
        }

        // Маппинг секций
        List<SectionDto> sections = Optional.ofNullable(entity.getSections())
                .orElse(Collections.emptyList())
                .stream()
                .map(DocumentMapper::toSectionDto) // Вызов статического метода
                .collect(Collectors.toList());

        ChapterDto dto = new ChapterDto();
        dto.setTitle(entity.getTitle());
        // ChapterEntity.conclusion маппится в оба поля DTO (content и conclusion)
        dto.setConclusion(entity.getConclusion());
        dto.setContent(entity.getConclusion());
        dto.setSections(sections);
        return dto;
    }

    private static SectionDto toSectionDto(SectionEntity entity) {
        if (entity == null) {
            return null;
        }

        List<String> hints = Optional.ofNullable(entity.getContentHints())
                .orElse(Collections.emptyList())
                .stream()
                .map(SectionContentHintEntity::getHint)
                .collect(Collectors.toList());

        List<String> refs = Optional.ofNullable(entity.getReferences())
                .orElse(Collections.emptyList())
                .stream()
                .map(SectionReferenceEntity::getReference)
                .collect(Collectors.toList());

        SectionDto dto = new SectionDto();
        dto.setTitle(entity.getTitle());
        dto.setContent(entity.getContent());
        dto.setContentHints(hints);
        dto.setReferences(refs); // <-- добавь в DTO это поле, если нужно
        return dto;
    }

}
