package ai.craft.formattingservice.service;

import ai.craft.formattingservice.client.StorageServiceClient;
import ai.craft.formattingservice.dto.DocumentDto;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.officeDocument.x2006.sharedTypes.STOnOff;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Service
@Slf4j
public class DocxExportService {

    private static final String DOC_FONT = "Times New Roman";
    private static final int FONT_SIZE = 14;
    private static final int HEADING1_SIZE = 16;
    private static final int TABLE_FONT_SIZE = 12;
    private static final int FIRST_LINE_INDENT = 720;
    private static final int LIST_INDENT_STEP = 360;

    private final StorageServiceClient storageServiceClient;
    private final ChartGenerationService chartGenerationService;
    private final DocumentContentParserService parserService;
    private BigInteger globalAbstractNumId = null;

    public DocxExportService(
            StorageServiceClient storageServiceClient,
            ChartGenerationService chartGenerationService,
            DocumentContentParserService parserService) {
        this.storageServiceClient = storageServiceClient;
        this.chartGenerationService = chartGenerationService;
        this.parserService = parserService;
    }

    public String createAndUploadDocx(DocumentDto document) throws IOException {
        byte[] content = createDocx(document);
        String filename = safeText(document.getTitle())
                .replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("\\s+", "_") + ".docx";
        return storageServiceClient.uploadDocument(content, filename);
    }

    public byte[] createDocx(DocumentDto document) throws IOException {
        log.info("📝 Генерация DOCX для документа '{}'", document.getTitle());

        parserService.reindexCitationsInDocumentDto(document);

        try (var doc = new XWPFDocument(); var os = new ByteArrayOutputStream()) {

            setDocumentMargins(doc);
            addTitlePage(doc, safeText(document.getTitle()));

            // Структурные элементы
            addPageBreak(doc);
            addHeading(doc, "ОГЛАВЛЕНИЕ", 1, ParagraphAlignment.CENTER);
            addTableOfContents(doc);
            addPageBreak(doc);

            // ВВЕДЕНИЕ: Нумерация 0.x (без номера главы)
            addHeading(doc, "ВВЕДЕНИЕ", 1, ParagraphAlignment.CENTER);
            List<DocumentContentParserService.ContentElement> introElements =
                    parserService.parseContent(safeText(document.getIntroduction()), 0, 0);
            numberAndProcessContentElements(introElements, 0, 0);
            renderContentElements(doc, introElements);

            addChapters(doc, document);

            // ЗАКЛЮЧЕНИЕ: Нумерация 0.x (без номера главы)
            addPageBreak(doc);
            addHeading(doc, "ЗАКЛЮЧЕНИЕ", 1, ParagraphAlignment.CENTER);
            List<DocumentContentParserService.ContentElement> conclusionElements =
                    parserService.parseContent(safeText(document.getConclusion()), 0, 0);

            numberAndProcessContentElements(conclusionElements, 0, 0);

            renderContentElements(doc, conclusionElements);

            addPageBreak(doc);
            addHeading(doc, "СПИСОК ИСПОЛЬЗОВАННЫХ ИСТОЧНИКОВ", 1, ParagraphAlignment.CENTER);
            addReferences(doc, document);

            addPageNumbers(doc);

            doc.write(os);
            log.info("✅ Документ '{}' успешно создан", document.getTitle());
            return os.toByteArray();
        } catch (Exception e) {
            log.error("❌ Ошибка при генерации DOCX '{}': {}", document.getTitle(), e.getMessage(), e);
            throw e;
        }
    }

    private void addChapters(XWPFDocument doc, DocumentDto document) {
        int chapterIndex = 1;
        for (var chapter : safeList(document.getChapters())) {
            addPageBreak(doc);
            String chapterTitle = chapterIndex + ". " + removeLeadingNumbering(safeText(chapter.getTitle()));
            addHeading(doc, chapterTitle, 1, ParagraphAlignment.LEFT);

            // Парсинг и рендеринг контента главы (нумерация X.Y)
            List<DocumentContentParserService.ContentElement> chapterElements =
                    parserService.parseContent(safeText(chapter.getContent()), chapterIndex, 0);
            numberAndProcessContentElements(chapterElements, chapterIndex, 0);
            renderContentElements(doc, chapterElements);

            int sectionIndex = 1;
            for (var section : safeList(chapter.getSections())) {
                String sectionTitle = safeText(section.getTitle());
                if (!sectionTitle.isBlank()) {
                    String numberedSectionTitle = chapterIndex + "." + sectionIndex + " " + removeLeadingNumbering(sectionTitle);
                    addHeading(doc, numberedSectionTitle, 2, ParagraphAlignment.LEFT);
                }

                // Парсинг и рендеринг контента секции (нумерация X.Y)
                List<DocumentContentParserService.ContentElement> sectionElements =
                        parserService.parseContent(safeText(section.getContent()), chapterIndex, sectionIndex);
                numberAndProcessContentElements(sectionElements, chapterIndex, sectionIndex);
                renderContentElements(doc, sectionElements);

                sectionIndex++;
            }
            chapterIndex++;
        }
    }

    /**
     * Присваивает порядковые номера таблицам/рисункам и выполняет замену плейсхолдеров в тексте.
     * Модифицирует список elements In-Place.
     */
    private void numberAndProcessContentElements(List<DocumentContentParserService.ContentElement> elements, int chapterNum, int sectionNum) {
        if (elements == null || elements.isEmpty()) return;

        int tableIndex = 1;
        int figureIndex = 1;

        // Карта для хранения соответствий: <Плейсхолдер "Таблица 1", Конечный номер "Таблица X.Y.Z">
        Map<String, String> replacements = new HashMap<>();

        // Определяем префикс номера (ГЛАВА.СЕКЦИЯ. или ГЛАВА. или пустая строка)
        String numberPrefix;
        if (chapterNum == 0) {
            // Для ВВЕДЕНИЯ/ЗАКЛЮЧЕНИЯ нумерация идет просто 1, 2, 3...
            numberPrefix = "";
        } else if (sectionNum > 0) {
            // Если есть номер секции (2.1), используем 2.1.
            numberPrefix = chapterNum + "." + sectionNum + ".";
        } else {
            // Если это контент главы без секции (2), используем 2.
            numberPrefix = chapterNum + ".";
        }

        // --- Шаг 1: Сбор номеров и создание карты замен ---
        for (DocumentContentParserService.ContentElement element : elements) {
            if (element instanceof DocumentContentParserService.TableData) {
                String oldPlaceholder = "Таблица " + tableIndex;
                String newNumber = numberPrefix + tableIndex;
                String newReference = "Таблица " + newNumber;

                // Добавляем замену с учетом разного регистра
                replacements.put(oldPlaceholder, newReference);
                replacements.put(oldPlaceholder.toLowerCase(), newReference);

                tableIndex++;
            } else if (element instanceof DocumentContentParserService.ChartData) {
                String oldPlaceholder = "Рисунок " + figureIndex;
                String newNumber = numberPrefix + figureIndex;
                String newReference = "Рисунок " + newNumber;

                // Добавляем замену с учетом разного регистра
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

                // Применяем замены в тексте абзаца
                String newText = text;
                for (Map.Entry<String, String> entry : replacements.entrySet()) {
                    newText = newText.replace(entry.getKey(), entry.getValue());
                }

                // Обновляем элемент в списке
                elements.set(i, new DocumentContentParserService.Paragraph(newText));

            } else if (element instanceof DocumentContentParserService.TableData(String title, String csvData)) {
                // Встраиваем финальный номер в заголовок таблицы для использования в addTable
                String finalNumber = numberPrefix + tableIndex++;
                String newTitle = finalNumber + " - " + title;
                elements.set(i, new DocumentContentParserService.TableData(newTitle, csvData));

            } else if (element instanceof DocumentContentParserService.ChartData(
                    String title, String type, String xAxis, String yAxis, String csvData
            )) {
                // Встраиваем финальный номер в заголовок графика для использования в addChart
                String finalNumber = numberPrefix + figureIndex++;
                String newTitle = finalNumber + " - " + title;
                elements.set(i, new DocumentContentParserService.ChartData(newTitle, type, xAxis, yAxis, csvData));
            }
        }
    }


    /**
     * Принимает уже обработанный список элементов.
     */
    private void renderContentElements(XWPFDocument doc, List<DocumentContentParserService.ContentElement> elements) {
        for (DocumentContentParserService.ContentElement element : elements) {
            if (element instanceof DocumentContentParserService.Paragraph(String text)) {
                addTextParagraph(doc, text);
            } else if (element instanceof DocumentContentParserService.TableData(String title, String csvData)) {
                // Заголовок содержит номер в формате "X.Y. - Title"
                addTable(doc, title, csvData);
            } else if (element instanceof DocumentContentParserService.ChartData(
                    String title, String type, String xAxis, String yAxis, String csvData
            )) {
                addChart(doc, title, type, xAxis, yAxis, csvData);
            } else if (element instanceof DocumentContentParserService.Heading(String title, int level)) {
                addHeading(doc, title, level, ParagraphAlignment.LEFT);
            }
        }
    }

    /**
     * Извлекает номер из заголовка и использует его для ГОСТ-нумерации.
     */
    private void addTable(XWPFDocument doc, String numberedTitle, String csvData) {
        // Ожидаемый формат: "X.Y. - Original Title"
        String[] parts = numberedTitle.split(" - ", 2);
        String number = parts[0];
        String title = parts.length > 1 ? parts[1] : numberedTitle;

        // Используем динамический номер Таблица X.Y. Title
        addFigureTitle(doc, "Таблица " + number + " " + title, ParagraphAlignment.CENTER);

        // ... остальной код метода addTable остается без изменений
        List<String[]> rows = Stream.of(csvData.split("\n"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .map(s -> s.split(";"))
                .toList();

        if (rows.isEmpty() || rows.getFirst().length == 0) return;

        XWPFTable table = doc.createTable(rows.size(), rows.getFirst().length);
        setTableStyles(table);

        for (int i = 0; i < rows.size(); i++) {
            String[] rowData = rows.get(i);
            XWPFTableRow row = table.getRow(i);
            while (row.getTableCells().size() < rowData.length) {
                row.addNewTableCell();
            }

            for (int j = 0; j < rowData.length; j++) {
                XWPFTableCell cell = row.getCell(j);
                XWPFParagraph para = cell.getParagraphArray(0);
                if (para == null) para = cell.addParagraph();

                para.setAlignment(ParagraphAlignment.LEFT);
                para.setSpacingBetween(1.0);
                para.setIndentationFirstLine(0);

                XWPFRun run = para.createRun();
                applyFont(run);
                run.setFontSize(TABLE_FONT_SIZE);
                run.setText(rowData[j].trim());

                if (i == 0) {
                    run.setBold(true);
                }
            }
        }
    }

    /**
     * Извлекает номер из заголовка и использует его для нумерации Рисунков.
     */
    private void addChart(XWPFDocument doc, String numberedTitle, String type, String xAxis, String yAxis, String csvData) {
        // Ожидаемый формат: "X.Y. - Original Title"
        String[] parts = numberedTitle.split(" - ", 2);
        String number = parts[0];
        String title = parts.length > 1 ? parts[1] : numberedTitle;

        // Улучшение: Проверка на минимальное количество данных (требуется заголовок + строка данных)
        if (csvData == null || csvData.isBlank() || csvData.split("\n").length < 2) {
            log.warn("⚠️ Пропущен график '{}'. Причина: Недостаточно строк данных (требуется заголовок + строка).", title);
            addTextParagraph(doc, " [График не сгенерирован: " + title + " (нет данных)] ");
            return;
        }

        try {
            // 1. Вызываем ChartGenerationService
            byte[] imageBytes = chartGenerationService.generateChart(title, type, xAxis, yAxis, csvData);

            if (imageBytes == null || imageBytes.length == 0) {
                addTextParagraph(doc, " [График не сгенерирован: " + title + "] ");
                return;
            }

            // 2. Добавляем заголовок (Рисунок) - Используем динамический номер
            addFigureTitle(doc, "Рисунок " + number + " " + title, ParagraphAlignment.CENTER);

            // 3. Добавляем изображение
            XWPFParagraph para = doc.createParagraph();
            para.setAlignment(ParagraphAlignment.CENTER);

            XWPFRun run = para.createRun();

            int widthPx = 400;
            int heightPx = 300;

            run.addPicture(
                    new ByteArrayInputStream(imageBytes),
                    Document.PICTURE_TYPE_PNG,
                    "chart.png",
                    Units.toEMU(widthPx),
                    Units.toEMU(heightPx)
            );

        } catch (Exception e) {
            log.error("❌ Не удалось добавить график '{}'. Тип: {}. Ошибка: {}", title, type, e.getMessage(), e);
            addTextParagraph(doc, " [Ошибка генерации графика: " + title + "] ");
        }
    }

    private void setDocumentMargins(XWPFDocument doc) {
        CTSectPr sectPr = doc.getDocument().getBody().addNewSectPr();
        CTPageMar pageMar = sectPr.addNewPgMar();
        pageMar.setLeft(BigInteger.valueOf(1700));
        pageMar.setRight(BigInteger.valueOf(850));
        pageMar.setTop(BigInteger.valueOf(1134));
        pageMar.setBottom(BigInteger.valueOf(1134));

        CTOnOff diffFirst = sectPr.addNewTitlePg();
        diffFirst.setVal(STOnOff.Factory.newValue(true));
    }

    private void addTitlePage(XWPFDocument doc, String title) {
        XWPFParagraph para = doc.createParagraph();
        para.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun run = para.createRun();
        applyFont(run);
        run.setFontSize(20);
        run.setBold(true);
        run.setText(title);
        run.addBreak();
    }

    private void addHeading(XWPFDocument doc, String text, int level, ParagraphAlignment align) {
        XWPFParagraph para = doc.createParagraph();
        para.setAlignment(align);
        para.setSpacingBetween(1.5);
        para.setIndentationFirstLine(FIRST_LINE_INDENT);

        CTPPr pPr = para.getCTP().isSetPPr() ? para.getCTP().getPPr() : para.getCTP().addNewPPr();
        CTDecimalNumber outlineLvl = pPr.isSetOutlineLvl() ? pPr.getOutlineLvl() : pPr.addNewOutlineLvl();
        outlineLvl.setVal(BigInteger.valueOf(level - 1));

        XWPFRun run = para.createRun();
        applyFont(run);
        run.setBold(true);
        run.setFontSize(level == 1 ? HEADING1_SIZE : FONT_SIZE);
        run.setText(text);
    }

    private void addTextParagraph(XWPFDocument doc, String text) {
        if (text == null || text.isBlank()) return;

        for (String line : text.split("\\n")) {
            if (line.isBlank()) continue;

            int level = 0;
            Matcher leadingSpaces = Pattern.compile("^(\\s+)").matcher(line);
            if (leadingSpaces.find()) {
                level += leadingSpaces.group(1).length() / 2;
                line = line.substring(leadingSpaces.end());
            }

            XWPFParagraph para = doc.createParagraph();
            para.setAlignment(ParagraphAlignment.BOTH);
            para.setSpacingBetween(1.5);
            para.setIndentationFirstLine(FIRST_LINE_INDENT + level * LIST_INDENT_STEP);

            Matcher listMatcher = Pattern.compile("^([\\da-zA-Z]+\\)|-)\\s+(.*)$").matcher(line.trim());
            if (listMatcher.matches()) {
                String symbol = listMatcher.group(1);
                line = listMatcher.group(2);
                BigInteger numId = getOrCreateNumbering(doc, level, symbol);
                para.setNumID(numId);
            }

            addFormattedTextWithInlineMath(para, line);
        }
    }

    private void addFigureTitle(XWPFDocument doc, String text, ParagraphAlignment align) {
        XWPFParagraph para = doc.createParagraph();
        para.setAlignment(align);
        para.setSpacingBetween(1.0);
        para.setSpacingBefore(100);
        para.setSpacingAfter(100);
        para.setIndentationFirstLine(0);

        XWPFRun run = para.createRun();
        applyFont(run);
        run.setItalic(true);
        run.setFontSize(FONT_SIZE);
        run.setText(text);
    }


    private BigInteger getOrCreateNumbering(XWPFDocument doc, int level, String symbol) {
        XWPFNumbering numbering = doc.getNumbering();
        if (numbering == null) numbering = doc.createNumbering();

        if (globalAbstractNumId == null) {
            CTAbstractNum ctAbstractNum = CTAbstractNum.Factory.newInstance();
            globalAbstractNumId = BigInteger.valueOf(System.currentTimeMillis() & 0xFFFFFFF);
            ctAbstractNum.setAbstractNumId(globalAbstractNumId);

            for (int i = 0; i < 10; i++) {
                CTLvl lvl = ctAbstractNum.addNewLvl();
                lvl.setIlvl(BigInteger.valueOf(i));
                lvl.addNewStart().setVal(BigInteger.ONE);
                lvl.addNewPPr().addNewInd().setLeft(BigInteger.valueOf(FIRST_LINE_INDENT + i * LIST_INDENT_STEP));

                if (i == 0) lvl.addNewNumFmt().setVal(STNumberFormat.DECIMAL);
                else lvl.addNewNumFmt().setVal(STNumberFormat.LOWER_LETTER);

                lvl.addNewLvlText().setVal(symbol != null ? symbol : "%1.");
            }

            XWPFAbstractNum abstractNum = new XWPFAbstractNum(ctAbstractNum);
            numbering.addAbstractNum(abstractNum);
        }

        return numbering.addNum(globalAbstractNumId);
    }

    private void addFormattedTextWithInlineMath(XWPFParagraph para, String text) {
        if (text == null || text.isBlank()) return;

        Pattern formulaPattern = Pattern.compile("\\$(.+?)\\$");
        Matcher formulaMatcher = formulaPattern.matcher(text);
        int last = 0;

        while (formulaMatcher.find()) {
            String before = text.substring(last, formulaMatcher.start());
            addMarkdownText(para, before);

            String formula = formulaMatcher.group(1);
            XWPFRun run = para.createRun();
            applyFont(run);
            run.setItalic(true);
            run.setFontSize(FONT_SIZE);
            run.setText(formula);

            last = formulaMatcher.end();
        }

        if (last < text.length()) addMarkdownText(para, text.substring(last));
    }

    private void addMarkdownText(XWPFParagraph para, String text) {
        if (text == null || text.isBlank()) return;
        boolean bold = false, italic = false;
        int idx = 0;
        Pattern mdPattern = Pattern.compile("\\*\\*|\\*");
        Matcher matcher = mdPattern.matcher(text);

        while (matcher.find()) {
            if (matcher.start() > idx) {
                String normalText = text.substring(idx, matcher.start());
                XWPFRun run = para.createRun();
                applyFont(run);
                run.setFontSize(FONT_SIZE);
                run.setBold(bold);
                run.setItalic(italic);
                run.setText(normalText);
            }
            String match = matcher.group();
            if ("**".equals(match)) bold = !bold;
            else if ("*".equals(match)) italic = !italic;
            idx = matcher.end();
        }

        if (idx < text.length()) {
            String remaining = text.substring(idx);
            XWPFRun run = para.createRun();
            applyFont(run);
            run.setFontSize(FONT_SIZE);
            run.setBold(bold);
            run.setItalic(italic);
            run.setText(remaining);
        }
    }

    private void addPageBreak(XWPFDocument doc) {
        doc.createParagraph().setPageBreak(true);
    }

    private void addPageNumbers(XWPFDocument doc) {
        XWPFHeaderFooterPolicy policy = doc.createHeaderFooterPolicy();
        XWPFParagraph para = policy.createFooter(XWPFHeaderFooterPolicy.DEFAULT).createParagraph();
        para.setAlignment(ParagraphAlignment.CENTER);

        XWPFRun begin = para.createRun();
        begin.getCTR().addNewFldChar().setFldCharType(STFldCharType.BEGIN);

        XWPFRun instr = para.createRun();
        instr.getCTR().addNewInstrText().setStringValue("PAGE");

        XWPFRun end = para.createRun();
        end.getCTR().addNewFldChar().setFldCharType(STFldCharType.END);
    }

    private void addTableOfContents(XWPFDocument doc) {
        XWPFParagraph tocPara = doc.createParagraph();
        var toc = tocPara.getCTP().addNewFldSimple();
        toc.setInstr("TOC \\o \"1-3\" \\h \\z \\u");
        toc.setDirty(STOnOff.Factory.newValue(true));
    }

    private void setTableStyles(XWPFTable table) {
        CTTblPr tblPr = table.getCTTbl().getTblPr();
        if (tblPr == null) tblPr = table.getCTTbl().addNewTblPr();

        CTTblWidth tblWidth = tblPr.isSetTblW() ? tblPr.getTblW() : tblPr.addNewTblW();
        tblWidth.setType(STTblWidth.DXA);
        tblWidth.setW(BigInteger.valueOf(8600));

        CTTblBorders borders = tblPr.isSetTblBorders() ? tblPr.getTblBorders() : tblPr.addNewTblBorders();

        CTBorder border = borders.addNewTop();
        border.setVal(STBorder.SINGLE);
        border.setSz(BigInteger.valueOf(4));
        border.setColor("auto");

        borders.setTop(border);
        borders.setBottom(border);
        borders.setLeft(border);
        borders.setRight(border);
        borders.setInsideH(border);
        borders.setInsideV(border);
    }

    private void addReferences(XWPFDocument doc, DocumentDto document) {
        var refs = safeList(document.getReferences());
        if (!refs.isEmpty()) {
            int i = 1;
            for (var ref : refs) {
                XWPFParagraph para = doc.createParagraph();
                para.setAlignment(ParagraphAlignment.LEFT);
                para.setIndentationFirstLine(FIRST_LINE_INDENT);
                XWPFRun run = para.createRun();
                applyFont(run);
                run.setText(i++ + ". " + ref.trim());
            }
        } else {
            addTextParagraph(doc, "Дополнить автоматически…");
        }
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : List.of();
    }

    private String safeText(String text) {
        return Objects.requireNonNullElse(text, "");
    }

    private String removeLeadingNumbering(String title) {
        return title == null ? "" :
                title.replaceFirst("^\\s*\\(?\\[?\\d+(?:[\\.|\\)]\\d+)*[\\.|\\)]?\\]?\\s*", "")
                        .replaceFirst("^\\s*[IVXLC]+[\\.\\)]\\s*", "").trim();
    }

    private void applyFont(XWPFRun run) {
        if (run == null) return;
        run.setFontFamily(DOC_FONT);
        run.setFontSize(FONT_SIZE);
        run.setColor("000000");

        var ctr = run.getCTR();
        var rpr = ctr.isSetRPr() ? ctr.getRPr() : ctr.addNewRPr();
        var fonts = rpr.sizeOfRFontsArray() > 0 ? rpr.getRFontsArray(0) : rpr.addNewRFonts();
        fonts.setAscii(DOC_FONT);
        fonts.setHAnsi(DOC_FONT);
        fonts.setCs(DOC_FONT);
        fonts.setEastAsia(DOC_FONT);
    }
}