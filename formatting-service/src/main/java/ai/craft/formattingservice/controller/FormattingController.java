package ai.craft.formattingservice.controller;

import ai.craft.formattingservice.dto.DocumentDto;
import ai.craft.formattingservice.service.DocxExportService;
import ai.craft.formattingservice.service.PdfExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/formatting")
@RequiredArgsConstructor
public class FormattingController {

    private final DocxExportService docxExportService;
    private final PdfExportService pdfExportService;

    // --- DOCX с загрузкой в storage-service ---
    @PostMapping("/export/docx")
    public ResponseEntity<String> exportToDocx(@RequestBody DocumentDto document) throws IOException {
        String fileUrl = docxExportService.createAndUploadDocx(document);
        return ResponseEntity.ok(fileUrl);
    }

    // --- PDF с загрузкой в storage-service ---
    @PostMapping("/export/pdf")
    public ResponseEntity<String> exportToPdf(@RequestBody DocumentDto document) throws IOException {
        String fileUrl = pdfExportService.createAndUploadPdf(document);
        return ResponseEntity.ok(fileUrl);
    }
}
