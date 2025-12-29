package ai.craft.formattingservice.service;

import ai.craft.formattingservice.dto.DocumentDto;
import ai.craft.formattingservice.dto.ChapterDto;
import ai.craft.formattingservice.dto.SectionDto; // Принимаем, что DTO доступны
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Сервис для парсинга исходного контента, содержащего HTML-подобные теги
 * (<TABLE_DATA>, <CHART_DATA>) и Markdown-заголовки (#), и для реиндексации ссылок.
 */
@Service
public class DocumentContentParserService {

    // Внутренние DTO/Records для структурированного представления контента
    public sealed interface ContentElement {}

    public record Paragraph(String text) implements ContentElement {}
    public record ChartData(String title, String type, String xAxis, String yAxis, String csvData) implements ContentElement {}
    public record TableData(String title, String csvData) implements ContentElement {}
    public record Heading(String title, int level) implements ContentElement {}

    private static final String ATTRIBUTE_VALUE = "\"([^\"]*?)\"";
    private static final Pattern CITATION_PATTERN = Pattern.compile("\\[\\d+\\]"); // Шаблон для поиска [N]

    // --- Компоненты объединенного регулярного выражения ---
    private static final String CHART_DATA_BLOCK =
            "<CHART_DATA\\s+title=" + ATTRIBUTE_VALUE +
                    "\\s+type=" + ATTRIBUTE_VALUE +
                    "(?:\\s+x_axis=" + ATTRIBUTE_VALUE + ")?" +
                    "(?:\\s+y_axis=" + ATTRIBUTE_VALUE + ")?" +
                    ">(.*?)</CHART_DATA>";

    private static final String TABLE_DATA_BLOCK =
            "<TABLE_DATA\\s+title=" + ATTRIBUTE_VALUE +
                    ">(.*?)</TABLE_DATA>";

    private static final Pattern ALL_DATA_TAGS_PATTERN = Pattern.compile(
            "(" + CHART_DATA_BLOCK + ")|(" + TABLE_DATA_BLOCK + ")",
            Pattern.DOTALL
    );

    private static final Pattern SUB_HEADING_PATTERN = Pattern.compile("^(#+)\\s*(.*)");


    /**
     * Основной метод парсинга. Извлекает теги данных, а оставшийся текст разбивает на параграфы и заголовки.
     * Ссылки в тексте должны быть предварительно реиндексированы глобально через reindexCitationsInDocumentDto.
     */
    public List<ContentElement> parseContent(String content, int chapterNum, int sectionNum) {
        if (content == null || content.isBlank()) {
            return List.of();
        }

        List<ContentElement> elements = new ArrayList<>();
        String remainingContent = content.trim();

        // 1. Извлечение тегов данных и парсинг промежуточного текста
        remainingContent = extractAllDataTagsSequentially(elements, remainingContent, chapterNum, sectionNum);

        // 2. Обработка оставшегося чистого текста (заголовки и параграфы)
        parseRemainingText(elements, remainingContent, chapterNum, sectionNum);

        // ⭐️ Реиндексация ссылок УДАЛЕНА отсюда и перенесена в DocxExportService для глобальной обработки DTO

        return elements;
    }

    // =========================================================================
    // ⭐️ НОВЫЙ БЛОК: ГЛОБАЛЬНАЯ РЕИНДЕКСАЦИЯ ССЫЛОК В DTO
    // =========================================================================

    /**
     * Производит последовательную замену всех ссылок типа [N] на порядковый номер,
     * начиная с [1], по всему документу (Введение -> Главы -> Заключение).
     *
     * @param document DTO документа, который будет изменен In-Place.
     */
    public void reindexCitationsInDocumentDto(DocumentDto document) {
        if (document == null) return;

        // Используем массив для передачи счетчика по ссылке
        int[] citationIndex = {1};

        if (document.getChapters() != null) {
            for (ChapterDto chapter : document.getChapters()) {
                // Контент секций
                if (chapter.getSections() != null) {
                    for (SectionDto section : chapter.getSections()) {
                        section.setContent(processTextAndReindex(section.getContent(), citationIndex));
                    }
                }
            }
        }

    }

    /**
     * Приватный вспомогательный метод для реиндексации текста и обновления счетчика.
     */
    private String processTextAndReindex(String text, int[] citationIndex) {
        if (text == null || text.isBlank()) return text;

        Matcher matcher = CITATION_PATTERN.matcher(text);
        StringBuilder newText = new StringBuilder();
        int lastAppendPosition = 0;
        int currentIndex = citationIndex[0]; // Начинаем с текущего глобального индекса

        while (matcher.find()) {
            newText.append(text, lastAppendPosition, matcher.start());
            // Вставляем новый порядковый индекс и увеличиваем счетчик
            newText.append("[").append(currentIndex++).append("]");
            lastAppendPosition = matcher.end();
        }

        newText.append(text.substring(lastAppendPosition));

        // Обновляем глобальный индекс счетчик
        citationIndex[0] = currentIndex;

        return newText.toString();
    }

    // ... Оставшиеся методы extractAllDataTagsSequentially и parseRemainingText
    // (Неизменены относительно предыдущего шага, кроме удаления вызова reindexCitations)


    /**
     * САМЫЙ НАДЕЖНЫЙ МЕТОД: Извлекает все теги данных (TABLE и CHART) за один проход,
     * гарантируя их последовательность и правильное определение границ.
     * Возвращает остаток контента после последнего тега.
     */
    private String extractAllDataTagsSequentially(List<ContentElement> elements, String content, int chapterNum, int sectionNum) {
        if (content == null || content.isBlank()) {
            return "";
        }

        Matcher matcher = ALL_DATA_TAGS_PATTERN.matcher(content);
        int lastEnd = 0; // Индекс контента, обработанного до сих пор

        while (matcher.find()) {

            // 1. Получаем текст, который находится между концом предыдущего элемента (lastEnd)
            // и началом текущего тега (matcher.start())
            String interText = content.substring(lastEnd, matcher.start());

            // Парсим этот промежуточный текст (абзацы/заголовки)
            parseRemainingText(elements, interText.trim(), chapterNum, sectionNum);

            // 2. Обрабатываем сам тег
            if (matcher.group(1) != null) {
                // Это CHART_DATA (Group 1 захвачен)
                String xAxis = matcher.group(4);
                String yAxis = matcher.group(5);
                String csvDataWithPipe = matcher.group(6);

                // ОБРАТНОЕ ПРЕОБРАЗОВАНИЕ: Замена разделителя строк '|' на '\n'
                String csvData = csvDataWithPipe != null ? csvDataWithPipe.replace('|', '\n').trim() : "";

                elements.add(new ChartData(
                        matcher.group(2),
                        matcher.group(3),
                        xAxis,
                        yAxis,
                        csvData
                ));
            } else if (matcher.group(7) != null) {
                // Это TABLE_DATA (Group 7 захвачен)
                String csvDataWithPipe = matcher.group(9);

                // ОБРАТНОЕ ПРЕОБРАЗОВАНИЕ: Замена разделителя строк '|' на '\n'
                String csvData = csvDataWithPipe != null ? csvDataWithPipe.replace('|', '\n').trim() : "";

                elements.add(new TableData(
                        matcher.group(8),
                        csvData
                ));
            }

            // 3. Обновляем позицию (lastEnd) на конец текущего найденного тега
            lastEnd = matcher.end();
        }

        // 4. Возвращаем остаток контента после последнего тега
        return content.substring(lastEnd);
    }

    /**
     * Парсит чистый текст, разбивая его на заголовки Markdown и абзацы.
     */
    private void parseRemainingText(List<ContentElement> elements, String text, int chapterNum, int sectionNum) {
        if (text == null || text.isBlank()) return;

        int subSectionIndex = 1;

        // text.split("\\R") для обработки всех видов переносов строк (CR, LF, CRLF).
        for (String line : text.split("\\R")) {
            String trimmedLine = line.trim();
            if (trimmedLine.isBlank()) {
                continue;
            }

            Matcher subHeadingMatcher = SUB_HEADING_PATTERN.matcher(trimmedLine);

            if (subHeadingMatcher.find()) {
                String markers = subHeadingMatcher.group(1);
                String title = subHeadingMatcher.group(2).trim();
                int baseHeadingLevel = markers.length() + 1;

                // ЛОГИКА НУМЕРАЦИИ 1.2.1
                if (baseHeadingLevel == 3 && chapterNum > 0 && sectionNum > 0) {
                    // Используем заголовок 1.2.1
                    String numberedTitle = chapterNum + "." + sectionNum + "." + subSectionIndex + " " + title;
                    elements.add(new Heading(numberedTitle, 3));
                    subSectionIndex++;
                } else {
                    // Используем обычный заголовок
                    elements.add(new Heading(title, baseHeadingLevel));
                }

            } else {
                // Оставшийся текст обрабатываем как обычный абзац
                elements.add(new Paragraph(line));
            }
        }
    }
}