package ai.craft.contentgenerationorchestrator.enums;

import lombok.Getter;

@Getter
public enum DocumentType {
    PROJECT(10, 20, 300),
    REPORT(10, 15, 300),
    REFERAT(10, 15, 300),
    COURSEWORK(25, 35, 500),
    ESSAY(0, 0, 300),
    TEXT(15, 20);

    private final int minPages;
    private final int maxPages;
    private final int wordCount;

    DocumentType(int minPages, int maxPages) {
        this(minPages, maxPages, 0);
    }

    DocumentType(int minPages, int maxPages, int wordCount) {
        this.minPages = minPages;
        this.maxPages = maxPages;
        this.wordCount = wordCount;
    }
}
