package ai.craft.storageservice.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FileDownloadService {

    private final DocumentService documentService;

    /**
     * Получает объект для скачивания файла.
     */
    public FileResourceData prepareFile(String objectName) throws Exception {
        InputStreamResource resource = documentService.downloadDocument(objectName);
        String contentType = getContentType(objectName);

        return new FileResourceData(resource, contentType, objectName);
    }

    /**
     * Определяет MIME-тип по расширению файла.
     */
    private String getContentType(String filename) {
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf(".") + 1).toLowerCase() : "";
        return switch (ext) {
            case "pdf" -> MediaType.APPLICATION_PDF_VALUE;
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "txt" -> MediaType.TEXT_PLAIN_VALUE;
            default -> MediaType.APPLICATION_OCTET_STREAM_VALUE;
        };
    }

    /**
     * DTO для передачи данных о файле контроллеру.
     */
    @Data
    @AllArgsConstructor
    public static class FileResourceData {
        private InputStreamResource resource;
        private String contentType;
        private String filename;
    }
}
