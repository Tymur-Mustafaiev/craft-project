package ai.craft.contentgenerationorchestrator.enums;

import lombok.Getter;

@Getter
public enum Language {
    RU("ru", "Русский"),
    EN("en", "English"),
    UA("ua", "Українська");

    private final String code;
    private final String displayName;

    Language(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public static Language from(String code) {
        if (code == null) return RU;
        for (Language lang : values()) {
            if (lang.code.equalsIgnoreCase(code)) return lang;
        }
        return RU; // по умолчанию русский
    }
}
