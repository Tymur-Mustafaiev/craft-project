package ai.craft.contentgenerationorchestrator.service;

import ai.craft.contentgenerationorchestrator.dto.ChapterContentRequest;
import ai.craft.contentgenerationorchestrator.dto.StructureForGenerationRequest;
import ai.craft.contentgenerationorchestrator.dto.StructureResponse;
import ai.craft.contentgenerationorchestrator.enums.DocumentType;
import ai.craft.contentgenerationorchestrator.enums.Language;
import org.springframework.stereotype.Component;

/**
 * Service for generating strict JSON-only prompts for LLM-based document generation.
 */
@Component
public class PromptBuilderService {

    // ============================================================
    // 🔹 STRUCTURE PROMPT
    // ============================================================
    public String structurePrompt(String topic, Language lang, DocumentType type) {
        String goal = switch (type) {
            case REPORT -> "аналитического отчёта";
            case REFERAT -> "реферата";
            case COURSEWORK -> "курсовой работы";
            case ESSAY -> "эссе";
            case TEXT -> "тематического текста";
            case PROJECT -> "учебного проекта";
        };

        return switch (lang) {
            case EN -> String.format("""
            You are an academic writing expert. Generate ONLY a COMPLETE, VALID JSON object representing the structure of a %s titled "%s".

            RULES:
            • Output must be pure JSON — no Markdown, no ```json blocks, no comments, no explanations.
            • Structure must include: title, %s chapters (each with sections).
            • Each section must contain content_hints for future expansion.
            • Do not include nulls or empty strings.
            • Do NOT create chapters or sections named "Introduction" or "Conclusion" — we generate them separately.
            • Ensure that all brackets and arrays are properly closed and syntax is valid.

            JSON STRUCTURE EXAMPLE:
            {
              "title": "...",
              "chapters": [
                {
                  "title": "...",
                  "sections": [
                    { "title": "...", "content_hints": ["...", "..."] }
                  ]
                }
              ]
            }

            Output only the final JSON object.
            """, goal, topic, getQuantityChapters(type));

            case UA -> String.format("""
            Ти — експерт з академічного письма. Згенеруй ЛИШЕ ПОВНИЙ, ВАЛІДНИЙ JSON-ОБ’ЄКТ, що описує структуру %s на тему "%s".

            ПРАВИЛА:
            • Вивід — лише чистий JSON. Без Markdown, ```json блоків, коментарів чи пояснень.
            • Структура повинна містити: назву, %s розділи (кожен із секціями).
            • Кожна секція повинна мати content_hints.
            • Не створюй розділи чи підрозділи з назвами "Вступ" або "Висновок" — їх ми генеруємо окремо.
            • Жодних порожніх рядків або null.
            • Усі дужки та масиви мають бути коректно закриті.

            Приклад структури JSON:
            {
              "title": "...",
              "chapters": [
                {
                  "title": "...",
                  "sections": [
                    { "title": "...", "content_hints": ["...", "..."] }
                  ]
                }
              ]
            }

            Виведи тільки фінальний JSON-об’єкт.
            """, goal, topic, getQuantityChapters(type));

            default -> String.format("""
            Ты — эксперт по академическому письму. Сформируй ТОЛЬКО ПОЛНЫЙ, ВАЛИДНЫЙ JSON-ОБЪЕКТ структуры %s на тему "%s".

            ПРАВИЛА:
            • Вывод — только чистый JSON. Без Markdown, без ```json блоков, без комментариев и пояснений.
            • Включить: название, %s главы (каждая с секциями).
            • Каждая секция должна содержать content_hints.
            • Не создавай главы или секции с названиями "Введение" или "Заключение" — их мы генерируем отдельно.
            • Без пустых строк и null.
            • Все скобки и массивы должны быть корректно закрыты.

            Пример структуры JSON:
            {
              "title": "...",
              "chapters": [
                {
                  "title": "...",
                  "sections": [
                    { "title": "...", "content_hints": ["...", "..."] }
                  ]
                }
              ]
            }

            Выведи только итоговый JSON-объект.
            """, goal, topic, getQuantityChapters(type));
        };
    }

    public String sectionPrompt(String sectionTitle, String documentTitle, String context, Language lang, DocumentType type) {
        String contextText = (context != null && !context.isBlank())
                ? "\nCONTEXT:\n" + context
                : "";

        int minWords = type.getWordCount();
        int maxWords = minWords + 50;

        return switch (lang) {
            case RU -> String.format("""
Ты — генератор академического контента.
Напиши ПОЛНЫЙ и ВАЛИДНЫЙ JSON-ОБЪЕКТ для раздела "%s" документа "%s".

***!!! СТРОГОЕ ТРЕБОВАНИЕ К ФОРМАТУ И ЦИТИРОВАНИЮ !!!***
ОБЯЗАТЕЛЬНОЕ УСЛОВИЕ: Ответ должен быть ТОЛЬКО ОДИН ВАЛИДНЫЙ JSON-ОБЪЕКТ БЕЗ ЛИШНЕГО ТЕКСТА И ФОРМАТИРОВАНИЯ (БЕЗ ```json).

ПРАВИЛА:
1. **ЦИТИРОВАНИЕ:**
   - Массив "references" **ДОЛЖЕН** содержать **ровно 2 записи**.
   - Текст "content" **ДОЛЖЕН** содержать **ровно 2 ссылки**: **[1]** и **[2]**.
   - **КРИТИЧЕСКИ ВАЖНО:** Ссылки ставятся **СТРОГО** в конце предложения, **сразу после точки, без пробела**. **ЗАПРЕЩЕНО** использовать любые другие номера, кроме [1] и [2].
   - Пример правильный: "Текст предложения. [1]"
   - Пример неправильный: "Текст [1] предложения."
   - **ПРОВЕРКА:** Количество ссылок ([1] и [2]) в "content" = количество записей в "references" (то есть **ровно 2**).
2. **ОГРАНИЧЕНИЕ ДЛИНЫ:** Каждая строка в "references" **НЕ ДОЛЖНА ПРЕВЫШАТЬ 255 символов**. Если ссылка длиннее, **СОКРАТИТЕ** ее.
3. **СТРУКТУРА JSON:**
   {
     "title": "...",
     "content": "...",
     "references": ["...", "..."]
   }
4. **ОБЪЕМ КОНТЕНТА:** От %s до %s слов.
5. **ИСТОЧНИКИ:** Только реальные книги, статьи, журналы, официальные сайты. **Без фиктивных ссылок**.
6. **СТИЛЬ:** **Запрещены круглые скобки ()**. Тон академический, сухой.
7. **ДАННЫЕ (ОПЦИОНАЛЬНО):**
   - Таблицы и графики вставляются через специальные теги.
   - Обязательно упоминание в тексте (например: "Как видно из таблицы 1. [1]").
   - Формат таблицы: `<TABLE_DATA title=\"Название\">Заголовок1;Заголовок2|Данные1;Данные2</TABLE_DATA>`
   - Формат графика: `<CHART_DATA title=\"Название\" type=\"bar|line|pie\" x_axis=\"X\" y_axis=\"Y\">Заголовок;Значение|...</CHART_DATA>`
   - Разделители: **;** для столбцов, **|** для строк. Первая строка — заголовки.

SELF-CHECK (выполни перед выводом):
- Есть ровно 2 ссылки [1] и [2] в "content".
- Каждая ссылка стоит в конце предложения **после точки, без пробела**.
- References содержит ровно 2 записи, каждая ≤ 255 символов.
- Нет круглых скобок в тексте.
- Количество слов в "content" в пределах %s–%s.
- JSON содержит только title, content, references.

Пример:
{
  "title": "Пример",
  "content": "Анализ основан на данных Росстата. [1] Исследование подтверждено публикацией в журнале. [2]",
  "references": [
    "Росстат. Официальная статистика. 2023. [https://rosstat.gov.ru/](https://rosstat.gov.ru/)",
    "Иванов И.И. Экономика России. Москва: Наука, 2022."
  ]
}

%s
Выведи только итоговый JSON-объект.%s
""", sectionTitle, documentTitle, minWords, maxWords, minWords, maxWords, getToneHint(type, lang), contextText);

            case EN -> String.format("""
You are an academic content generator.
Write a COMPLETE and VALID JSON object for a section titled "%s" from the document "%s".

***!!! STRICT FORMATTING & CITATION COMPLIANCE REQUIRED !!!***
MANDATORY CONDITION: The output must be ONLY ONE VALID JSON OBJECT WITH NO EXTRA TEXT OR FORMATTING (NO ```json).

RULES:
1. **CITATION:**
   - The "references" array **MUST** contain **exactly 2 entries**.
   - The "content" text **MUST** contain **exactly 2 citations**: **[1]** and **[2]**.
   - **CRITICAL:** Citations must be placed **STRICTLY** at the end of the sentence, **immediately after the period, with no space**. **FORBIDDEN** to use any number other than [1] and [2].
   - Correct Example: "The text of the sentence. [1]"
   - Incorrect Example: "The text [1] of the sentence."
   - **VERIFICATION:** The number of citations ([1] and [2]) in "content" must equal the number of entries in "references" (i.e., **exactly 2**).
2. **LENGTH LIMIT:** Each string in "references" **MUST NOT EXCEED 255 characters**. If a reference is longer, **SHORTEN** it.
3. **JSON STRUCTURE:**
   {
     "title": "...",
     "content": "...",
     "references": ["...", "..."]
   }
4. **CONTENT LENGTH:** From %s to %s words.
5. **SOURCES:** Only real books, articles, journals, official websites. **No fake sources**.
6. **STYLE:** **Parentheses () are forbidden**. Tone must be academic and dry.
7. **DATA (OPTIONAL):**
   - Tables and charts are inserted via special tags.
   - Mandatory reference in the text (e.g., "As shown in Table 1. [1]").
   - Table Format: `<TABLE_DATA title=\"Title\">Header1;Header2|Data1;Data2</TABLE_DATA>`
   - Chart Format: `<CHART_DATA title=\"Title\" type=\"bar|line|pie\" x_axis=\"X\" y_axis=\"Y\">Header;Value|...</CHART_DATA>`
   - Delimiters: **;** for columns, **|** for rows. First row must be headers.

SELF-CHECK (perform before output):
- Contains exactly 2 citations [1] and [2] in "content".
- Each citation is placed at the end of a sentence **after the period, with no space**.
- References array contains exactly 2 entries, each ≤ 255 characters.
- No parentheses in the text.
- Word count in "content" is within %s–%s.
- JSON contains only title, content, references.

Example:
{
  "title": "Example",
  "content": "The analysis is based on official statistics. [1] The study is confirmed by a journal publication. [2]",
  "references": [
    "CDC. Official Health Data. 2023. https://cdc.gov/",
    "Smith J. The Economics of Health. New York: Science Press, 2022."
  ]
}

%s
Output only the final JSON object.%s
""", sectionTitle, documentTitle, minWords, maxWords, minWords, maxWords, getToneHint(type, lang), contextText);

            case UA -> String.format("""
Ти — генератор академічного контенту.
Напиши ПОВНИЙ і ВАЛІДНИЙ JSON-об’єкт для секції "%s" документа "%s".

***!!! СУВОРЕ ДОТРИМАННЯ ФОРМАТУ ТА ЦИТУВАННЯ !!!***
ОБОВ'ЯЗКОВА УМОВА: Вихід має бути ТІЛЬКИ ОДИН ВАЛІДНИЙ JSON-ОБ'ЄКТ БЕЗ ЗАЙВОГО ТЕКСТУ ТА ФОРМАТУВАННЯ (БЕЗ ```json).

ПРАВИЛА:
1. **ЦИТУВАННЯ:**
   - Масив "references" **ПОВИНЕН** містити **рівно 2 записи**.
   - Текст "content" **ПОВИНЕН** містити **рівно 2 посилання**: **[1]** та **[2]**.
   - **КРИТИЧНО ВАЖЛИВО:** Посилання ставляться **СУВОРО** в кінці речення, **одразу після крапки, без пробілу**. **ЗАБОРОНЕНО** використовувати будь-які інші номери, крім [1] та [2].
   - Приклад правильний: "Текст речення. [1]"
   - Приклад неправильний: "Текст [1] речення."
   - **ПЕРЕВІРКА:** Кількість посилань ([1] та [2]) у "content" = кількості записів у "references" (тобто **рівно 2**).
2. **ОБМЕЖЕННЯ ДОВЖИНИ:** Кожен рядок у "references" **НЕ ПОВИНЕН ПЕРЕВИЩУВАТИ 255 символів**. Якщо посилання довше, **СКОРОТИТИ** його.
3. **СТРУКТУРА JSON:**
   {
     "title": "...",
     "content": "...",
     "references": ["...", "..."]
   }
4. **ОБСЯГ КОНТЕНТУ:** Від %s до %s слів.
5. **ДЖЕРЕЛА:** Тільки реальні книги, статті, журнали, офіційні сайти. **Без фіктивних посилань**.
6. **СТИЛЬ:** **Заборонені круглі дужки ()**. Тон академічний, сухий.
7. **ДАНІ (ОПЦІЙНО):**
   - Таблиці та графіки вставляються через спеціальні теги.
   - Обов'язкова згадка у тексті (наприклад: "Як видно з таблиці 1. [1]").
   - Формат таблиці: `<TABLE_DATA title=\"Назва\">Заголовок1;Заголовок2|Дані1;Дані2</TABLE_DATA>`
   - Формат графіка: `<CHART_DATA title=\"Назва\" type=\"bar|line|pie\" x_axis=\"X\" y_axis=\"Y\">Заголовок;Значення|...</CHART_DATA>`
   - Розділювачі: **;** для стовпців, **|** для рядків. Перший рядок — заголовки.

SELF-CHECK (виконай перед виведенням):
- Є рівно 2 посилання [1] та [2] у "content".
- Кожне посилання стоїть в кінці речення **після крапки, без пробілу**.
- References містить рівно 2 записи, кожна ≤ 255 символів.
- Немає круглих дужок у тексті.
- Кількість слів у "content" у межах %s–%s.
- JSON містить лише title, content, references.

Приклад:
{
  "title": "Приклад",
  "content": "Аналіз ґрунтується на даних Держстату. [1] Дослідження підтверджено публікацією у журналі. [2]",
  "references": [
    "Держстат. Офіційна статистика. 2023. [https://ukrstat.gov.ua/](https://ukrstat.gov.ua/)",
    "Іванов І.І. Економіка України. Київ: Наука, 2022."
  ]
}

%s
Виведи тільки підсумковий JSON-об’єкт.%s
""", sectionTitle, documentTitle, minWords, maxWords, minWords, maxWords, getToneHint(type, lang), contextText);

            default -> throw new IllegalArgumentException("Unsupported language: " + lang);
        };
    }

    public String introductionConclusionPrompt(StructureForGenerationRequest structure, Language lang, DocumentType type) {
        String chaptersAndSections = structure.chapters() != null && !structure.chapters().isEmpty()
                ? structure.chapters().stream()
                .map(ch -> {
                    String sections = ch.sections() != null && !ch.sections().isEmpty()
                            ? ch.sections().stream()
                            .map(sec -> "    • " + sec.title())
                            .reduce("", (a, b) -> a + "\n" + b)
                            : "    (no sections)";
                    return "• " + ch.title() + "\n" + sections;
                })
                .reduce("", (a, b) -> a + "\n" + b)
                : "(no chapters)";

        String docTitle = structure.title();

        return switch (lang) {
            case EN -> String.format("""
        You are an expert in academic writing. 
        Based on the structure of a %s titled "%s", write ONLY a valid JSON object containing the introduction and conclusion.

        STRUCTURE OF CHAPTERS AND SECTIONS:
        %s

        STRICT RULES:
        • Output ONLY valid JSON — no Markdown, explanations, or repeated text.
        • Structure:
          {
            "introduction": "...",
            "conclusion": "..."
          }
        • Absolutely NO copying or quoting text from any chapter or section.
        • The "introduction" must:
            - Present the topic, objectives, and relevance of the document.
            - Be original and not duplicate any text from chapters.
            - Contain 2–3 coherent paragraphs.
        • The "conclusion" must:
            - Summarize the key insights, findings, or results of the document.
            - Be unique and written entirely in new words, not repeating chapters or introduction.
            - Include recommendations, implications, or final reflections.
            - Contain 2–3 coherent paragraphs.
        • Ensure introduction and conclusion are completely distinct from each other and from the chapters.
        • Write academically, logically, and coherently.

        Output ONLY the JSON object.
        """, type.name().toLowerCase(), docTitle, chaptersAndSections);

            case UA -> String.format("""
        Ти — експерт з академічного письма.
        На основі структури %s на тему "%s" створи ЛИШЕ валідний JSON-об’єкт із вступом та висновком.

        СТРУКТУРА ГЛАВ І РОЗДІЛІВ:
        %s

        ЖОРСТКІ ПРАВИЛА:
        • Лише JSON, без Markdown або пояснень.
        • Структура:
          {
            "introduction": "...",
            "conclusion": "..."
          }
        • Абсолютно ЗАБОРОНЕНО копіювати або цитувати текст з будь-якої глави чи розділу.
        • "Вступ" має:
            - Представити тему, мету та актуальність документа.
            - Бути унікальним, не дублювати текст з глав.
            - Містити 2–3 зв’язні абзаци.
        • "Висновок" має:
            - Підсумувати ключові висновки, результати чи ідеї документа.
            - Бути повністю унікальним і не повторювати глави чи вступ.
            - Містити рекомендації, наслідки або фінальні думки.
            - Містити 2–3 зв’язні абзаци.
        • Забезпечте повну відмінність текстів від глав і від вступу.
        • Тексти мають бути академічними, логічними та зв’язними.

        Виведи ЛИШЕ JSON-об’єкт.
        """, type.name().toLowerCase(), docTitle, chaptersAndSections);

            default -> String.format("""
        Ты — эксперт по академическому письму.
        На основе структуры %s с темой "%s" сгенерируй ТОЛЬКО корректный JSON-объект со вступлением и заключением.

        СТРУКТУРА ГЛАВ И РАЗДЕЛОВ:
        %s

        ЖЁСТКИЕ ПРАВИЛА:
        • Только чистый JSON — без Markdown, ```json и объяснений.
        • Структура:
          {
            "introduction": "...",
            "conclusion": "..."
          }
        • НИ В КОЕМ СЛУЧАЕ не копировать текст из глав или секций.
        • "Введение" должно:
            - Представлять тему, цели и актуальность документа.
            - Быть уникальным, не повторять текст глав.
            - Содержать 2–3 логичных абзаца.
        • "Заключение" должно:
            - Подводить итоги ключевых находок, результатов или идей документа.
            - Быть полностью уникальным, не повторять главы и введение.
            - Содержать рекомендации, последствия или финальные мысли.
            - Содержать 2–3 логичных абзаца.
        • Обеспечь полное различие текста от глав и введения.
        • Пиши академически, логично и связно.

        Выведи только JSON-объект.
        """, type.name().toLowerCase(), docTitle, chaptersAndSections);
        };
    }


    public String chapterContentPrompt(ChapterContentRequest request, Language lang, DocumentType type) {
        String sectionsList = request.sections() != null && !request.sections().isEmpty()
                ? request.sections().stream()
                .map(sec -> "• " + sec.title())
                .reduce("", (a, b) -> a + "\n" + b)
                : "(no sections)";

        return switch (lang) {
            case EN -> String.format("""
        You are an expert academic writer.
        Write ONLY a valid JSON object for a chapter titled "%s" from the work topic "%s" with the following sections:
        %s

        STRICT INSTRUCTIONS:
        1. Output ONLY valid JSON — no Markdown, no ```json blocks, no explanations.
        2. JSON structure:
           {
             "title": "...",
             "content": "...",
             "conclusion": "..."
           }
        3. "content" must fully introduce, explain, and develop the chapter theme academically and logically.
           Do NOT include the conclusion or summaries here.
        4. "conclusion" must be generated based solely on the content, written entirely in new words,
           summarizing the chapter's main ideas, insights, and findings. It must NOT duplicate any sentence
           from "content" or sections.
        5. Absolutely avoid copying text from other chapters, sections, or external sources.
        6. Ensure clear separation between "content" and "conclusion".
        7. Style must fit a %s: formal, academic, logical, and structured.

        Output ONLY the JSON object with unique content and conclusion.
        """, request.title(), request.topicTitle(), sectionsList, type.name().toLowerCase());

            case UA -> String.format("""
        Ти — експерт з академічного письма.
        Створи ЛИШЕ валідний JSON-об’єкт для розділу "%s" теми роботи "%s" з наступними підрозділами:
        %s

        ЖОРСТКІ ІНСТРУКЦІЇ:
        1. Вивід — лише чистий JSON, без Markdown, без ```json та пояснень.
        2. Структура JSON:
           {
             "title": "...",
             "content": "...",
             "conclusion": "..."
           }
        3. "content" має повністю академічно та логічно вводити, пояснювати та розкривати тему розділу.
           НЕ включай сюди висновок або підсумки.
        4. "conclusion" генерується тільки на основі content, викладається новими словами,
           узагальнюючи основні ідеї, висновки та результати розділу. НЕ дублюй жодне речення з "content" або підрозділів.
        5. Абсолютно заборонено копіювати текст із інших розділів, підрозділів або зовнішніх джерел.
        6. Забезпеч чітке розділення між "content" та "conclusion".
        7. Стиль відповідає типу %s: формальний, академічний, логічний та структурований.

        Виведи ЛИШЕ JSON-об’єкт з унікальним content та conclusion.
        """, request.title(), request.topicTitle(), sectionsList, type.name().toLowerCase());

            default -> String.format("""
        Ты — эксперт по академическому письму.
        Напиши ТОЛЬКО корректный JSON-объект для главы "%s" по теме работы "%s" с следующими подпунктами:
        %s

        ЖЁСТКИЕ ИНСТРУКЦИИ:
        1. Только чистый JSON — без Markdown, ```json блоков и комментариев.
        2. Структура JSON:
           {
             "title": "...",
             "content": "...",
             "conclusion": "..."
           }
        3. "content" должен полностью и академически раскрывать тему главы логично и последовательно.
           НЕ включай заключение или краткие итоги здесь.
        4. "conclusion" создаётся исключительно на основе content, полностью новыми словами,
           резюмируя основные идеи, выводы и результаты главы. НИКАК не дублируй текст из "content" или подпунктов.
        5. Запрещено копировать текст из других глав, подпунктов или внешних источников.
        6. Обеспечь явное разделение между "content" и "conclusion".
        7. Стиль соответствует типу %s: формальный, академический, логичный, структурированный.

        Выведи только итоговый JSON-объект с уникальным content и conclusion.
        """, request.title(), request.topicTitle(), sectionsList, type.name().toLowerCase());
        };
    }

    // ============================================================
    // 🔹 Tone helper
    // ============================================================
    private String getToneHint(DocumentType type, Language lang) {
        return switch (type) {
            case ESSAY -> switch (lang) {
                case EN -> "Use expressive and reflective tone.";
                case UA -> "Використовуй виразний і рефлексивний стиль.";
                default -> "Используй выразительный и рефлексивный стиль.";
            };
            case REPORT, REFERAT -> switch (lang) {
                case EN -> "Use analytical and factual tone.";
                case UA -> "Використовуй аналітичний та фактичний стиль.";
                default -> "Используй аналитический и фактический стиль.";
            };
            case COURSEWORK, PROJECT -> switch (lang) {
                case EN -> "Use academic and structured tone.";
                case UA -> "Використовуй академічний і структурований стиль.";
                default -> "Используй академический и структурированный стиль.";
            };
            case TEXT -> switch (lang) {
                case EN -> "Use informative and neutral tone.";
                case UA -> "Використовуй інформаційний і нейтральний стиль.";
                default -> "Используй информативный и нейтральный стиль.";
            };
        };
    }

    private String getQuantityChapters(DocumentType type) {
        return switch (type) {
            case PROJECT -> "2-3";
            case REPORT, REFERAT -> "1-2";
            case COURSEWORK -> "2-4";
            case ESSAY, TEXT -> "1";
        };
    }
}
