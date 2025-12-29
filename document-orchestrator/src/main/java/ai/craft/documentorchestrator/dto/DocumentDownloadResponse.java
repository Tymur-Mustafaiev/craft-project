package ai.craft.documentorchestrator.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.MediaType;
import reactor.core.publisher.Flux;

@Getter
@Setter
@AllArgsConstructor
public class DocumentDownloadResponse {

    private byte[] fileBytes; // поток для отдачи файла
    private String filename;
    private MediaType mediaType;
}
