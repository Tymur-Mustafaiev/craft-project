package ai.craft.documentorchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
public class DocumentOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocumentOrchestratorApplication.class, args);
    }

}
