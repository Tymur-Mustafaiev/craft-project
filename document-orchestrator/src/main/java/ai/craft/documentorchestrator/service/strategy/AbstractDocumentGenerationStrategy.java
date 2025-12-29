package ai.craft.documentorchestrator.service.strategy;

import ai.craft.documentorchestrator.dto.StructureResponse;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;

@Slf4j
public abstract class AbstractDocumentGenerationStrategy implements DocumentGenerationStrategy {

    protected void appendToSections(StructureResponse base) {
        if (base.getChapters() == null) return;
        base.getChapters().forEach(ch -> {
            if (ch.getSections() != null) {
                ch.getSections().forEach(sec -> {
                    String current = sec.getContent() != null ? sec.getContent() : "";
                    sec.setContent(current);
                });
            }
        });
    }

    protected void clearChapters(StructureResponse base) {
        base.setChapters(Collections.emptyList());
    }

    protected void setIntroAndConclusion(StructureResponse base, String intro, String conclusion) {
        base.setIntroduction(intro);
        base.setConclusion(conclusion);
    }
}
