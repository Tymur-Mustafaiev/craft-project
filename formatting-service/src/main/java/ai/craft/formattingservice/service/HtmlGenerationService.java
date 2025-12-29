package ai.craft.formattingservice.service;

import ai.craft.formattingservice.dto.DocumentDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Сервис для генерации HTML-контента, использующий DocumentContentParserService
 * для структурированного контента (таблицы, графики) и согласованный с логикой DOCX.
 */
@Service
@Slf4j
public class HtmlGenerationService {

    private static final String FONT_FAMILY = "Times New Roman";
    private static final String CSV_DELIMITER = ";";

    private final DocumentContentParserService parserService;

    public HtmlGenerationService(DocumentContentParserService parserService) {
        this.parserService = parserService;
    }

    public String generateHtml(DocumentDto document) {
        log.info("🧩 Generating full HTML for document: {}", document.getTitle());

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"/>")
                .append("<title>").append(escapeHtml(document.getTitle())).append("</title>")
                .append("<style>");

        html.append("body { font-family: '").append(FONT_FAMILY).append("', serif; font-size: 14pt; line-height: 1.5; color:#000; margin: 2cm 1.5cm 2cm 3cm; }")
                .append("h1, h2, h3, h4, h5, h6 { font-weight: bold; page-break-after: avoid; }")
                .append("h1 { text-align: center; font-size: 20pt; margin-top: 2cm; margin-bottom: 2cm; }")
                .append("h2 { font-size: 16pt; text-align: left; margin-top: 1.5cm; }") // Level 1 Headings
                .append("h3 { font-size: 14pt; text-align: left; margin-top: 1cm; }") // Level 2 Headings
                // Внутренние заголовки, если таковые будут
                .append("h4 { font-size: 14pt; text-align: left; margin-top: 0.8cm; }")

                .append("p { text-indent: 1.25cm; text-align: justify; margin-top: 0.5cm; }")
                .append(".heading-center { text-align: center; text-indent: 0; }")
                .append(".figure-caption { font-style: italic; text-align: center; margin-top: 0.5cm; margin-bottom: 0.5cm; font-size: 14pt; text-indent: 0; }")

                // Стиль таблицы для openhtmltopdf
                .append("table { border-collapse: collapse; margin: 1cm auto; width: 100%; font-size: 12pt; }")
                .append("table, th, td { border: 1px solid black; }")
                .append("th, td { padding: 4px; text-align: left; line-height: 1.0; text-indent: 0; }")

                .append(".no-indent { text-indent: 0; }")
                .append(".ref-item { text-indent: 1.25cm; }")

                // Стиль для списков - имитация отступа
                .append("ol.list, ul.list { list-style-position: outside; padding-left: 2.5cm; margin-left: 0; }")
                .append("ol.list li, ul.list li { margin-top: 0.2cm; text-indent: -1.25cm; }")

                .append("</style></head><body>");

        // 1. ТИТУЛЬНЫЙ ЛИСТ
        html.append("<h1 class='heading-center'>").append(escapeHtml(document.getTitle())).append("</h1>")
                .append("<div style='page-break-after: always;'></div>");

        // 2. ОГЛАВЛЕНИЕ
        html.append("<h2 class='heading-center'>ОГЛАВЛЕНИЕ</h2>")
                .append("<div style='page-break-after: always;'></div>");


        // 3. ВВЕДЕНИЕ
        html.append("<h2 class='heading-center'>ВВЕДЕНИЕ</h2>");
        List<DocumentContentParserService.ContentElement> introElements = parserService.parseContent(safeText(document.getIntroduction()), 0, 0);
        numberAndProcessContentElements(introElements, 0, 0);
        renderContentElementsToHtml(html, introElements);
        html.append("<div style='page-break-after: always;'></div>");

        // 4. ГЛАВЫ
        int chapterIndex = 1;
        for (var chapter : safeList(document.getChapters())) {
            html.append("<div style='page-break-before: always;'></div>");
            String chapterTitle = chapterIndex + ". " + escapeHtml(removeLeadingNumbering(safeText(chapter.getTitle())));
            // H2 в DOCX используется для Главы (Level 1 Outline) с выравниванием влево
            html.append("<h2>").append(chapterTitle).append("</h2>");

            // Контент главы
            List<DocumentContentParserService.ContentElement> chapterElements =
                    parserService.parseContent(safeText(chapter.getContent()), chapterIndex, 0);
            numberAndProcessContentElements(chapterElements, chapterIndex, 0);
            renderContentElementsToHtml(html, chapterElements);

            // Секции
            int sectionIndex = 1;
            for (var section : safeList(chapter.getSections())) {
                String sectionTitle = safeText(section.getTitle());
                if (!sectionTitle.isBlank()) {
                    String numberedSectionTitle = chapterIndex + "." + sectionIndex + " " + escapeHtml(removeLeadingNumbering(sectionTitle));
                    // H3 в DOCX используется для Секции (Level 2 Outline)
                    html.append("<h3>").append(numberedSectionTitle).append("</h3>");
                }

                // Контент секции
                List<DocumentContentParserService.ContentElement> sectionElements =
                        parserService.parseContent(safeText(section.getContent()), chapterIndex, sectionIndex);
                numberAndProcessContentElements(sectionElements, chapterIndex, sectionIndex);
                renderContentElementsToHtml(html, sectionElements);

                sectionIndex++;
            }
            chapterIndex++;
        }

        // 5. ЗАКЛЮЧЕНИЕ
        html.append("<div style='page-break-before: always;'></div>");
        html.append("<h2 class='heading-center'>ЗАКЛЮЧЕНИЕ</h2>");
        List<DocumentContentParserService.ContentElement> conclusionElements =
                parserService.parseContent(safeText(document.getConclusion()), 0, 0);
        numberAndProcessContentElements(conclusionElements, 0, 0);
        renderContentElementsToHtml(html, conclusionElements);
        html.append("<div style='page-break-after: always;'></div>");

        // 6. СПИСОК ИСПОЛЬЗОВАННЫХ ИСТОЧНИКОВ
        html.append("<h2 class='heading-center'>СПИСОК ИСПОЛЬЗОВАННЫХ ИСТОЧНИКОВ</h2>");
        addReferencesToHtml(html, document);

        html.append("</body></html>");
        log.info("✅ HTML generated for document: {}", document.getTitle());
        return html.toString();
    }

    /**
     * Рендеринг элементов контента в HTML.
     */
    private void renderContentElementsToHtml(StringBuilder html, List<DocumentContentParserService.ContentElement> elements) {
        for (DocumentContentParserService.ContentElement element : elements) {
            if (element instanceof DocumentContentParserService.Paragraph(String text)) {
                html.append(generateParagraphHtml(text));

            } else if (element instanceof DocumentContentParserService.TableData(String numberedTitle, String csvData)) {
                html.append(createHtmlTable(numberedTitle, csvData));

            } else if (element instanceof DocumentContentParserService.ChartData(
                    String numberedTitle, String type, String xAxis, String yAxis, String csvData
            )) {
                html.append(createHtmlFigure(numberedTitle, type, xAxis, yAxis, csvData));
            } else if (element instanceof DocumentContentParserService.Heading(String title, int level)) {
                // Внутренние заголовки (ниже H3)
                int htmlLevel = Math.min(level + 1, 6);
                html.append("<h").append(htmlLevel).append(" class='no-indent'>").append(escapeHtml(title)).append("</h").append(htmlLevel).append(">");
            }
        }
    }

    /**
     * Генерирует HTML для абзаца с поддержкой базового форматирования и списков.
     * Повторяет логику DocxExportService, которая ищет \n и пытается определить списки.
     */
    private String generateParagraphHtml(String text) {
        if (text == null || text.isBlank()) return "";

        StringBuilder paragraphHtml = new StringBuilder();
        boolean inList = false;

        // Разделяем по \n, как это делает addTextParagraph в DOCX, чтобы корректно обработать списки и переносы.
        String[] lines = text.split("\\n");

        for (String line : lines) {
            if (line.isBlank()) continue;

            String trimmedLine = line.trim();
            // Проверка на простые маркеры списка: нумерация (1.), буквы (a)), дефис (-)
            boolean isListItem = trimmedLine.matches("^(?:[\\da-zA-Z]+\\.|[\\da-zA-Z]+\\)|-)\\s+.*$");

            if (isListItem) {
                // Если мы обнаружили элемент списка, но не открыли контейнер
                if (!inList) {
                    paragraphHtml.append("<ol class='list'>");
                    inList = true;
                }
                // Удаляем отступ и маркер (они будут заданы CSS/HTML тегами)
                String content = trimmedLine.replaceFirst("^(?:[\\da-zA-Z]+\\.|[\\da-zA-Z]+\\)|-)\\s+", "");
                paragraphHtml.append("<li>").append(applySimpleMarkdown(content)).append("</li>");
            } else {
                // Если мы вышли из списка, закрываем контейнер
                if (inList) {
                    paragraphHtml.append("</ol>");
                    inList = false;
                }
                // Обычный абзац
                paragraphHtml.append("<p>").append(applySimpleMarkdown(line)).append("</p>");
            }
        }

        // Закрываем контейнер, если закончили обработку текста внутри списка
        if (inList) {
            paragraphHtml.append("</ol>");
        }

        return paragraphHtml.toString();
    }

    /**
     * Упрощенная эмуляция addFormattedTextWithInlineMath и addMarkdownText.
     * Обрабатывает $...$ (курсив/формула), **...** (жирный) и *...* (курсив).
     */
    private String applySimpleMarkdown(String text) {
        String t = escapeHtml(text);

        // 1. Inline Math: $...$ на <em>...</em> (как в DOCX service)
        t = t.replaceAll("\\$(.+?)\\$", "<em>$1</em>");

        // 2. Bold: **...** на <strong>...</strong>
        t = t.replaceAll("\\*\\*(.*?)\\*\\*", "<strong>$1</strong>");

        // 3. Italic: *...* на <em>...</em> (Обрабатывается после Bold)
        t = t.replaceAll("\\*(.*?)\\*", "<em>$1</em>");

        // Убираем потенциально оставшиеся символы (если форматирование не закрыто)
        t = t.replace("*", "");

        return t;
    }


    // --- ЛОГИКА НУМЕРАЦИИ (скопирована из DocxExportService для согласованности) ---

    /**
     * Присваивает порядковые номера таблицам/рисункам и выполняет замену плейсхолдеров в тексте.
     * Модифицирует список elements In-Place.
     */
    private void numberAndProcessContentElements(List<DocumentContentParserService.ContentElement> elements, int chapterNum, int sectionNum) {
        if (elements == null || elements.isEmpty()) return;

        int tableIndex = 1;
        int figureIndex = 1;

        Map<String, String> replacements = new HashMap<>();

        String numberPrefix;
        if (chapterNum == 0) {
            numberPrefix = "";
        } else if (sectionNum > 0) {
            numberPrefix = chapterNum + "." + sectionNum + ".";
        } else {
            numberPrefix = chapterNum + ".";
        }

        // --- Шаг 1: Сбор номеров и создание карты замен ---
        for (DocumentContentParserService.ContentElement element : elements) {
            if (element instanceof DocumentContentParserService.TableData) {
                String oldPlaceholder = "Таблица " + tableIndex;
                String newNumber = numberPrefix + tableIndex;
                String newReference = "Таблица " + newNumber;

                replacements.put(oldPlaceholder, newReference);
                replacements.put(oldPlaceholder.toLowerCase(), newReference);

                tableIndex++;
            } else if (element instanceof DocumentContentParserService.ChartData) {
                String oldPlaceholder = "Рисунок " + figureIndex;
                String newNumber = numberPrefix + figureIndex;
                String newReference = "Рисунок " + newNumber;

                replacements.put(oldPlaceholder, newReference);
                replacements.put(oldPlaceholder.toLowerCase(), newReference);

                figureIndex++;
            }
        }

        // --- Шаг 2: Применение замен и обновление DTO ---
        tableIndex = 1;
        figureIndex = 1;

        for (int i = 0; i < elements.size(); i++) {
            DocumentContentParserService.ContentElement element = elements.get(i);

            if (element instanceof DocumentContentParserService.Paragraph(String text)) {
                // Используем Pattern.quote для безопасной замены плейсхолдеров
                for (Map.Entry<String, String> entry : replacements.entrySet()) {
                    text = text.replaceAll(Pattern.quote(entry.getKey()), entry.getValue());
                }

                elements.set(i, new DocumentContentParserService.Paragraph(text));

            } else if (element instanceof DocumentContentParserService.TableData(String title, String csvData)) {
                String finalNumber = numberPrefix + tableIndex++;
                String newTitle = finalNumber + " - " + title;
                elements.set(i, new DocumentContentParserService.TableData(newTitle, csvData));

            } else if (element instanceof DocumentContentParserService.ChartData(
                    String title, String type, String xAxis, String yAxis, String csvData
            )) {
                String finalNumber = numberPrefix + figureIndex++;
                String newTitle = finalNumber + " - " + title;
                elements.set(i, new DocumentContentParserService.ChartData(newTitle, type, xAxis, yAxis, csvData));
            }
        }
    }


    // --- РЕНДЕРИНГ ТАБЛИЦ И РИСУНКОВ ---

    private String createHtmlTable(String numberedTitle, String csvData) {
        // Ожидаемый формат: "X.Y. - Original Title"
        String[] parts = numberedTitle.split(" - ", 2);
        String number = parts[0];
        String title = parts.length > 1 ? parts[1] : numberedTitle;

        StringBuilder tableHtml = new StringBuilder();

        // 1. Заголовок таблицы (ГОСТ-стиль: над таблицей, по центру)
        tableHtml.append("<p class='figure-caption'>").append("Таблица ").append(number).append(" ").append(escapeHtml(title)).append("</p>");

        List<String[]> rows = Stream.of(csvData.split("\n"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .map(s -> s.split(CSV_DELIMITER))
                .toList();

        if (rows.isEmpty() || rows.getFirst().length == 0) return "";

        // 2. Тело таблицы
        tableHtml.append("<table>");
        for (int i = 0; i < rows.size(); i++) {
            tableHtml.append("<tr>");
            String[] rowData = rows.get(i);
            for (String rowDatum : rowData) {
                String cellContent = escapeHtml(rowDatum.trim());
                if (i == 0) {
                    tableHtml.append("<th>").append(cellContent).append("</th>");
                } else {
                    tableHtml.append("<td>").append(cellContent).append("</td>");
                }
            }
            tableHtml.append("</tr>");
        }
        tableHtml.append("</table>");
        return tableHtml.toString();
    }

    private String createHtmlFigure(String numberedTitle, String type, String xAxis, String yAxis, String csvData) {
        // Ожидаемый формат: "X.Y. - Original Title"
        String[] parts = numberedTitle.split(" - ", 2);
        String number = parts[0];
        String title = parts.length > 1 ? parts[1] : numberedTitle;

        // 1. Заголовок Рисунка (в стиле DOCX - СНАЧАЛА заголовок)
        String captionHtml = "<p class='figure-caption'>Рисунок " + number + " " + escapeHtml(title) + "</p>";

        // 2. Блок для изображения (заглушка для PDF)
        // DOCX использует 400x300.
        String placeholderDiv = String.format(
                "<div class='heading-center' style='margin: 1cm 0;'>" +
                        "<div style='width: 400px; height: 300px; border: 1px dashed #ccc; background-color: #f0f0f0; line-height: 300px; text-align: center; font-size: 10pt; color: #555;'>График: %s<br>Тип: %s</div>" +
                        "</div>",
                escapeHtml(title), escapeHtml(type)
        );

        // Возвращаем в порядке: Caption -> Image (согласованно с DOCX)
        return captionHtml + placeholderDiv;
    }

    private void addReferencesToHtml(StringBuilder html, DocumentDto document) {
        var refs = safeList(document.getReferences());
        if (!refs.isEmpty()) {
            int i = 1;
            html.append("<ol style='margin-left: 0; padding-left: 0;'>"); // Убираем стандартный отступ OL
            for (var ref : refs) {
                // Используем p с классом для отступа
                html.append("<p class='ref-item'>").append(i++).append(". ").append(escapeHtml(safeText(ref))).append("</p>");
            }
            html.append("</ol>");
        } else {
            html.append("<p class='no-indent'>Дополнить автоматически…</p>");
        }
    }


    // ---------- helpers ----------

    public String generateHtmlLight(DocumentDto document) {
        // ... (Этот метод должен быть удален или переписан, если он не используется)
        // Если он вам нужен, перепишите его логику по аналогии с generateHtml,
        // используя parserService.
        return ""; // Возвращаем пустую строку, чтобы не ломать компиляцию
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String safeText(String text) {
        return Objects.requireNonNullElse(text, "");
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : List.of();
    }

    private String removeLeadingNumbering(String title) {
        return title == null ? "" :
                title.replaceFirst("^\\s*\\(?\\[?\\d+(?:[\\.|\\)]\\d+)*[\\.|\\)]?\\]?\\s*", "")
                        .replaceFirst("^\\s*[IVXLC]+[\\.\\)]\\s*", "").trim();
    }
}