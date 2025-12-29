package ai.craft.storageservice.controller;

import ai.craft.storageservice.service.DocumentService;
import ai.craft.storageservice.service.FileDownloadService;
import org.apache.tomcat.util.http.fileupload.util.mime.MimeUtility;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("api/v1/storage/document")
public class DocumentController {

    private final DocumentService documentService;

    private final FileDownloadService fileDownloadService;

    public DocumentController(DocumentService documentService, FileDownloadService fileDownloadService) {
        this.documentService = documentService;
        this.fileDownloadService = fileDownloadService;
    }

    @PostMapping
    public ResponseEntity<String> uploadDocument(@RequestParam("file") MultipartFile file) {
        try {
            String documentUrl = documentService.uploadDocument(file);
            return ResponseEntity.ok(documentUrl);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to upload document: " + e.getMessage());
        }
    }

    @GetMapping("/{objectName:.+}")
    public ResponseEntity<InputStreamResource> downloadDocument(@PathVariable String objectName) {
        try {
            var fileData = fileDownloadService.prepareFile(objectName);

            // Декодируем оригинальное имя файла из S3 (если оно в MIME-encoded формате)
            String decodedFilename;
            try {
                decodedFilename = MimeUtility.decodeText(fileData.getFilename());
            } catch (Exception ex) {
                decodedFilename = fileData.getFilename(); // fallback
            }

            // Кодируем имя файла для UTF-8
            String encodedFilename = java.net.URLEncoder.encode(decodedFilename, StandardCharsets.UTF_8)
                    .replaceAll("\\+", "%20");

            String contentDisposition = "attachment; filename=\"" + decodedFilename + "\"; filename*=UTF-8''" + encodedFilename;

            return ResponseEntity.ok()
                    .header("Content-Disposition", contentDisposition)
                    .header("Content-Type", fileData.getContentType()) // PDF, DOCX, TXT и др.
                    .body(fileData.getResource());

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }



    @DeleteMapping("/{objectName}")
    public ResponseEntity<String> deleteDocument(@PathVariable String objectName) {
        try {
            documentService.deleteDocument(objectName);
            return ResponseEntity.ok("Document deleted successfully");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to delete document: " + e.getMessage());
        }
    }

    @PutMapping("/{objectName}")
    public ResponseEntity<String> updateDocument(@RequestParam("file") MultipartFile file, @PathVariable String objectName) {
        try {
            documentService.updateDocument(file, objectName);
            return ResponseEntity.ok("Document updated successfully");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to update document: " + e.getMessage());
        }
    }
}