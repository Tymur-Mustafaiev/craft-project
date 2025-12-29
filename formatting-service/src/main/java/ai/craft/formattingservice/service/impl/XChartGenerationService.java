package ai.craft.formattingservice.service.impl;

import ai.craft.formattingservice.service.ChartGenerationService;
import lombok.extern.slf4j.Slf4j;
import org.knowm.xchart.BitmapEncoder;
import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;
import org.knowm.xchart.CategorySeries;
import org.knowm.xchart.PieChart;
import org.knowm.xchart.PieChartBuilder;
import org.knowm.xchart.style.Styler.LegendPosition;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
public class XChartGenerationService implements ChartGenerationService {

    private static final String CSV_DELIMITER = ";";
    private static final int CHART_WIDTH = 800;
    private static final int CHART_HEIGHT = 600;

    @Override
    public byte[] generateChart(String title, String type, String xAxis, String yAxis, String csvData) throws IOException {
        try {
            // Парсинг CSV данных: Category (row[0]) и Value (row[1])
            List<String[]> parsedData = parseCsvData(csvData);
            if (parsedData.size() < 2 || parsedData.getFirst().length < 2) {
                throw new IllegalArgumentException("CSV data must contain header and at least one data row with 2 columns: Category and Value.");
            }

            List<String> categories = new ArrayList<>();
            List<Number> values = new ArrayList<>();
            // Используем заголовок второго столбца как название серии (если это не Pie)
            String seriesName = parsedData.getFirst()[1].trim();

            // Начинаем парсинг с первой строки данных (индекс 1)
            for (int i = 1; i < parsedData.size(); i++) {
                String[] row = parsedData.get(i);
                if (row.length >= 2) {
                    try {
                        categories.add(row[0].trim());

                        // ⭐️ ИСПРАВЛЕНИЕ: Очистка строки перед парсингом
                        String valueString = row[1].trim();
                        String cleanedValue = valueString
                                .replace(',', '.') // Замена запятой на точку
                                .replace('%', ' ');   // Удаление символа %

                        values.add(Double.parseDouble(cleanedValue.trim()));

                    } catch (NumberFormatException e) {
                        // Эта ветка теперь будет срабатывать только для действительно нечисловых данных
                        log.warn("Skipping row with invalid number format: {}", row[1]);
                    }
                }
            }

            if (categories.isEmpty()) {
                // Это исключение теперь будет вызываться только если нет валидных данных
                throw new IllegalStateException("No valid data rows found in CSV for chart generation.");
            }

            // Выбираем тип графика и генерируем
            return switch (type.toLowerCase()) {
                case "bar" -> createBarChart(title, xAxis, yAxis, categories, values, seriesName);
                case "line" -> createLineChart(title, xAxis, yAxis, categories, values, seriesName);
                case "pie" -> createPieChart(title, categories, values);
                default -> throw new IllegalArgumentException("Unsupported chart type: " + type);
            };
        } catch (Exception e) {
            log.error("❌ Chart generation failed for '{}' ({})", title, type, e);
            throw new IOException("Failed to generate chart image: " + e.getMessage(), e);
        }
    }

    private List<String[]> parseCsvData(String csvData) {
        return Stream.of(csvData.split("\n"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .map(s -> s.split(CSV_DELIMITER, -1))
                .collect(Collectors.toList());
    }

    // --- Методы для создания конкретных типов графиков ---

    private byte[] createBarChart(String title, String xAxisTitle, String yAxisTitle,
                                  List<String> categories, List<Number> values, String seriesName) throws IOException {

        CategoryChart chart = new CategoryChartBuilder()
                .width(CHART_WIDTH).height(CHART_HEIGHT)
                .title(title)
                .xAxisTitle(xAxisTitle)
                .yAxisTitle(yAxisTitle)
                .build();

        chart.getStyler().setLegendPosition(LegendPosition.InsideNW);
        chart.getStyler().setChartTitleVisible(true);

        // Use RenderStyle instead of setChartType
        chart.addSeries(seriesName, categories, values)
                .setChartCategorySeriesRenderStyle(CategorySeries.CategorySeriesRenderStyle.Bar);

        return encodeToPng(chart);
    }


    private byte[] createLineChart(String title, String xAxisTitle, String yAxisTitle,
                                   List<String> categories, List<Number> values, String seriesName) throws IOException {

        CategoryChart chart = new CategoryChartBuilder()
                .width(CHART_WIDTH).height(CHART_HEIGHT)
                .title(title)
                .xAxisTitle(xAxisTitle)
                .yAxisTitle(yAxisTitle)
                .build();

        chart.getStyler().setLegendPosition(LegendPosition.InsideNW);
        chart.getStyler().setChartTitleVisible(true);

        // Use RenderStyle instead of setChartType
        chart.addSeries(seriesName, categories, values)
                .setChartCategorySeriesRenderStyle(CategorySeries.CategorySeriesRenderStyle.Line);

        return encodeToPng(chart);
    }


    private byte[] createPieChart(String title, List<String> categories, List<Number> values) throws IOException {
        PieChart chart = new PieChartBuilder()
                .width(CHART_WIDTH).height(CHART_HEIGHT)
                .title(title)
                .build();

        chart.getStyler().setLegendPosition(LegendPosition.InsideNW);
        chart.getStyler().setChartTitleVisible(true);

        // Добавляем каждую категорию как отдельную часть круговой диаграммы
        for (int i = 0; i < categories.size(); i++) {
            // В логах была ошибка здесь: Index 0 out of bounds for length 0,
            // так как categories была пуста. Теперь categories должна быть заполнена.
            chart.addSeries(categories.get(i), values.get(i));
        }

        return encodeToPng(chart);
    }

    // --- Метод для кодирования в PNG ---

    private byte[] encodeToPng(Object chart) throws IOException {
        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            if (chart instanceof CategoryChart categoryChart) {
                BitmapEncoder.saveBitmap(categoryChart, os, BitmapEncoder.BitmapFormat.PNG);
            } else if (chart instanceof PieChart pieChart) {
                BitmapEncoder.saveBitmap(pieChart, os, BitmapEncoder.BitmapFormat.PNG);
            } else {
                throw new IllegalArgumentException("Unsupported chart type for encoding.");
            }
            return os.toByteArray();
        }
    }
}