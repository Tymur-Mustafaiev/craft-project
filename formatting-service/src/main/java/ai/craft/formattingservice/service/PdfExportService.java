package ai.craft.formattingservice.service;

import ai.craft.formattingservice.client.StorageServiceClient;
import ai.craft.formattingservice.dto.DocumentDto;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfExportService {

    private final HtmlGenerationService htmlGenerationService;
    private final StorageServiceClient storageServiceClient;

    private static final String FONT_PATH_TIMES = "fonts/TimesNewRoman.ttf";
    private static final String FONT_FAMILY_TIMES = "Times New Roman";

    private static final String FONT_PATH_DEJAVU = "fonts/DejaVuSans.ttf";
    private static final String FONT_FAMILY_DEJAVU = "DejaVu Sans";

    public String createAndUploadPdf(DocumentDto document) throws IOException {
        byte[] pdfContent = createPdf(document);
        String filename = document.getTitle().replaceAll("\\s+", "_") + ".pdf";
        return storageServiceClient.uploadDocument(pdfContent, filename);
    }

    public byte[] createPdf(DocumentDto document) throws IOException {
        log.info("Generating PDF for document: {}", document.getTitle());
        String htmlContent = htmlGenerationService.generateHtml(document);

        // 💡 Исправление: <br> → <br/> для XHTML
        htmlContent = htmlContent.replaceAll("<br>", "<br/>");

        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();

            builder.useFastMode();
            builder.withHtmlContent(htmlContent, null);
            builder.toStream(os);

            registerFonts(builder);

            builder.run();
            log.info("PDF successfully generated for document: {}", document.getTitle());
            return os.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate PDF for '{}': {}", document.getTitle(), e.getMessage(), e);
            throw new IOException("PDF generation failed", e);
        }
    }

    public byte[] createPdfLight(DocumentDto document) throws IOException {
        log.info("Generating LIGHT PDF for document: {}", document.getTitle());
        String htmlContent = htmlGenerationService.generateHtmlLight(document);

        // 💡 Исправление: <br> → <br/> для XHTML
        htmlContent = htmlContent.replaceAll("<br>", "<br/>");

        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();

            builder.useFastMode();
            builder.withHtmlContent(htmlContent, null);
            builder.toStream(os);

            registerFonts(builder);

            builder.run();
            log.info("LIGHT PDF successfully generated for document: {}", document.getTitle());
            return os.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate LIGHT PDF for '{}': {}", document.getTitle(), e.getMessage(), e);
            throw new IOException("PDF generation failed", e);
        }
    }

    private void registerFonts(PdfRendererBuilder builder) {
        try {
            // Times New Roman
            builder.useFont(() -> {
                try {
                    return new ClassPathResource(FONT_PATH_TIMES).getInputStream();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }, FONT_FAMILY_TIMES, 400, PdfRendererBuilder.FontStyle.NORMAL, true);
            log.debug("Custom font '{}' registered", FONT_PATH_TIMES);

            // DejaVu Sans
            builder.useFont(() -> {
                try {
                    return new ClassPathResource(FONT_PATH_DEJAVU).getInputStream();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }, FONT_FAMILY_DEJAVU, 400, PdfRendererBuilder.FontStyle.NORMAL, true);
            log.debug("Custom font '{}' registered", FONT_PATH_DEJAVU);

        } catch (Exception ex) {
            log.warn("⚠️ Could not register fonts. PDF may show fallback fonts. Error: {}", ex.getMessage());
        }
    }
}
