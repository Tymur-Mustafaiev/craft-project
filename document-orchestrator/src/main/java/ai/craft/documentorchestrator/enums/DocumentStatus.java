package ai.craft.documentorchestrator.enums;

public enum DocumentStatus {

    // 🔹 Этап планирования и структуры
    PLANNING,
    GENERATING_STRUCTURE,
    STRUCTURE_GENERATED,
    STRUCTURE_FAILED,

    // 🔹 Этап контента
    GENERATING_CONTENT,
    CONTENT_GENERATED,
    CONTENT_PARTIALLY_GENERATED,
    CONTENT_RECOVERING,
    CONTENT_RECOVERY_FAILED,

    // 🔹 Этап ссылок
    ENRICHING_REFERENCES,
    REFERENCES_ENRICHED,
    REFERENCES_FAILED,

    // 🔹 Этап форматирования
    FORMATTING,
    FORMATTED,
    FORMATTING_FAILED,

    // 🔹 Финальные статусы
    COMPLETED,
    PARTIALLY_COMPLETED,
    FAILED,

    // 🔹 Этап восстановления документа
    RECOVERING,            // Начало процесса восстановления
    RECOVERED,             // Документ восстановлен (текст/секции обновлены)
    RECOVERY_FAILED;       // Не удалось восстановить документ

    public static boolean isReadyForDownload(String status) {
        return FORMATTED.name().equalsIgnoreCase(status)
                || COMPLETED.name().equalsIgnoreCase(status)
                || PARTIALLY_COMPLETED.name().equalsIgnoreCase(status)
                || RECOVERED.name().equalsIgnoreCase(status);
    }
}

