package ai.craft.formattingservice.service;

import java.io.IOException;

/**
 * Сервис для преобразования CSV-данных и параметров графика в байтовый массив изображения (например, PNG).
 * Этот сервис должен быть реализован с использованием специализированной библиотеки (например, JFreeChart, XChart).
 */
public interface ChartGenerationService {

    /**
     * Генерирует изображение графика на основе предоставленных данных и параметров.
     *
     * @param title Заголовок графика.
     * @param type Тип графика (bar, line, pie).
     * @param xAxis Название оси X.
     * @param yAxis Название оси Y.
     * @param csvData Данные в формате CSV (с разделителем ';').
     * @return Байтовый массив изображения (например, PNG), готовый для вставки в Word.
     * @throws IOException В случае ошибки генерации или кодирования изображения.
     */
    byte[] generateChart(String title, String type, String xAxis, String yAxis, String csvData) throws IOException;
}