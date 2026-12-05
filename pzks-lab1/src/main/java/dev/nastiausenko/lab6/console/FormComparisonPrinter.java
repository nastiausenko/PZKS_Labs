package dev.nastiausenko.lab6.console;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab6.ExpressionForm;
import dev.nastiausenko.lab6.ExpressionFormCollector;
import dev.nastiausenko.lab6.FormEvaluation;
import dev.nastiausenko.lab6.FormSearchResult;
import dev.nastiausenko.lab6.FormSource;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class FormComparisonPrinter {
    private static final String UNDEFINED = "—";
    private static final List<String> METRIC_HEADERS = List.of("Операції", "Крит. шлях", "T1", "Tp", "S", "η");

    public void print(ExpressionFormCollector.Result collected, FormSearchResult result,
                      SystemConfig config, PrintStream out) {
        Objects.requireNonNull(collected, "Зібрану множину форм не задано");
        Objects.requireNonNull(result, "Результат дослідження не задано");
        Objects.requireNonNull(config, "Конфігурацію системи не задано");
        Objects.requireNonNull(out, "Потік виведення не задано");

        printStatistics(collected, result, out);
        printGenerationWarning(collected, result, out);
        printSummary(result, config, out);
        printBestForm(result, config, out);
    }

    private void printStatistics(ExpressionFormCollector.Result collected, FormSearchResult result, PrintStream out) {
        long lab3Count = countSource(collected, FormSource.LAB3_GENERATED);
        long lab4Count = countSource(collected, FormSource.LAB4_GENERATED);
        long candidates = collected.forms().stream().mapToLong(form -> form.sources().size()).sum();
        long successful = result.evaluations().stream().filter(FormEvaluation::successful).count();

        out.println("\nСтатистика генерації форм ЛР-6");
        out.println("Форм у множині ЛР-3: " + lab3Count);
        out.println("Форм у множині ЛР-4: " + lab4Count);
        out.println("Кандидатів з усіх джерел: " + candidates);
        out.println("Дублікатів між джерелами: " + (candidates - collected.forms().size()));
        out.println("Унікальних форм: " + collected.forms().size());
        out.println("Успішно промодельовано: " + successful);
        out.println("Невдалих моделювань: " + (result.evaluations().size() - successful));
        out.println("Кандидати враховують також початкову, відсортовану, збалансовану та найкращу форми.");
    }

    private long countSource(ExpressionFormCollector.Result collected, FormSource source) {
        return collected.forms().stream().filter(form -> form.sources().contains(source)).count();
    }

    private void printGenerationWarning(ExpressionFormCollector.Result collected, FormSearchResult result,
                                         PrintStream out) {
        if (!collected.truncated() && !result.truncated()) {
            return;
        }

        out.println("\nУвага: множина форм неповна через обмеження генерації.");
        List<String> limitedLabs = new ArrayList<>();
        if (collected.lab3Truncated()) {
            limitedLabs.add("ЛР-3");
        }
        if (collected.lab4Truncated()) {
            limitedLabs.add("ЛР-4");
        }
        if (!limitedLabs.isEmpty()) {
            out.println("Обмеження спрацювали в: " + String.join(", ", limitedLabs) + ".");
        }
        out.println("Результати стосуються лише дослідженої множини; глобальний оптимум не гарантовано.");
    }

    private void printSummary(FormSearchResult result, SystemConfig config, PrintStream out) {
        out.println("\nЗведена таблиця результатів моделювання");
        out.println("Час — у тактах; S = T1 / Tp; η = S / P.");
        List<String> headers = prefixed(METRIC_HEADERS, "ID", "Джерело");
        List<List<String>> rows = result.evaluations().stream()
                .map(evaluation -> prefixed(metricCells(evaluation, config),
                        id(evaluation.form()), laboratories(evaluation.form())))
                .toList();
        printTable(headers, rows, out);

        for (FormEvaluation evaluation : result.evaluations()) {
            if (!evaluation.successful()) {
                out.printf("%s — не вдалося промоделювати: %s%n", id(evaluation.form()), evaluation.error());
            }
        }
        out.println("— позначає невизначений показник або відсутній результат моделювання.");
    }

    private void printBestForm(FormSearchResult result, SystemConfig config, PrintStream out) {
        out.println("\nКількість форм із мінімальним Tp: " + result.bestForms().size());
        if (result.bestForms().isEmpty()) {
            out.println("Найкращу форму не визначено: немає успішно промодельованих форм.");
            return;
        }

        FormEvaluation best = result.bestForms().get(0);
        PerformanceMetrics metrics = best.metrics();
        out.println("Форми з мінімальним Tp: " + result.bestForms().stream()
                .map(evaluation -> id(evaluation.form())).collect(Collectors.joining(", ")));
        out.println("Найкраща форма серед досліджених: " + id(best.form()));
        out.println("Вираз: " + best.form().expression());
        out.println("Джерела: " + best.form().sources().stream().map(FormSource::getLabel)
                .collect(Collectors.joining("; ")));
        out.printf("Операцій: %d; критичний шлях: %d; T1: %d; Tp: %d.%n",
                best.graph().operations().size(), metrics.criticalPathTime(),
                metrics.sequentialTime(), metrics.parallelTime());
        out.printf("Прискорення S: %s; ефективність η: %s.%n",
                formatRatio(metrics.speedup()), formatPercent(metrics.efficiency()));
        out.println("За однакового Tp пріоритет мають менший T1 та менша кількість операцій.");

        printBaselineComparison(result, best, config, out);
    }

    private void printBaselineComparison(FormSearchResult result, FormEvaluation best,
                                         SystemConfig config, PrintStream out) {
        out.println("\nПорівняння з початковою формою ЛР-2");
        FormEvaluation baseline = result.evaluations().stream()
                .filter(evaluation -> evaluation.form().sources().contains(FormSource.LAB2_PARALLEL))
                .findFirst().orElse(null);

        if (baseline == null) {
            out.println("Початкової форми ЛР-2 немає серед результатів моделювання.");
            return;
        }

        List<List<String>> rows = List.of(
                prefixed(metricCells(baseline, config), "ЛР-2 (" + id(baseline.form()) + ")"),
                prefixed(metricCells(best, config), "Найкраща (" + id(best.form()) + ")"));
        printTable(prefixed(METRIC_HEADERS, "Форма"), rows, out);

        if (!baseline.successful()) {
            out.println("Порівняння часу неможливе: початкову форму ЛР-2 не вдалося промоделювати.");
            return;
        }

        long initialTime = baseline.metrics().parallelTime();
        long difference = initialTime - best.metrics().parallelTime();
        OptionalDouble reduction = initialTime == 0 ? OptionalDouble.empty()
                : OptionalDouble.of(difference / (double) initialTime);
        out.printf("Скорочення Tp, такти: %d (%s).%n", difference, formatPercent(reduction));
        if (difference == 0) {
            out.println("Початкова форма ЛР-2 вже має мінімальний Tp.");
        }
    }

    private List<String> metricCells(FormEvaluation evaluation, SystemConfig config) {
        String operations = Integer.toString(evaluation.graph().operations().size());
        if (!evaluation.successful()) {
            return List.of(operations,
                    Long.toString(PerformanceMetrics.criticalPathTime(evaluation.graph(), config)),
                    Long.toString(PerformanceMetrics.sequentialTime(evaluation.graph(), config)),
                    UNDEFINED, UNDEFINED, UNDEFINED);
        }

        PerformanceMetrics metrics = evaluation.metrics();
        return List.of(operations, Long.toString(metrics.criticalPathTime()), Long.toString(metrics.sequentialTime()),
                Long.toString(metrics.parallelTime()), formatRatio(metrics.speedup()), formatPercent(metrics.efficiency()));
    }

    private String laboratories(ExpressionForm form) {
        return form.sources().stream().map(source -> switch (source) {
            case LAB2_PARALLEL -> "ЛР-2";
            case LAB3_SORTED, LAB3_BALANCED, LAB3_GENERATED -> "ЛР-3";
            case LAB4_BEST, LAB4_GENERATED -> "ЛР-4";
        }).distinct().collect(Collectors.joining(", "));
    }

    private String id(ExpressionForm form) {
        return "F" + form.id();
    }

    private String formatRatio(OptionalDouble value) {
        return value.isPresent() ? "%.2f".formatted(value.getAsDouble()) : UNDEFINED;
    }

    private String formatPercent(OptionalDouble value) {
        return value.isPresent() ? "%.2f %%".formatted(value.getAsDouble() * 100) : UNDEFINED;
    }

    private List<String> prefixed(List<String> cells, String... prefix) {
        List<String> row = new ArrayList<>(List.of(prefix));
        row.addAll(cells);
        return row;
    }

    private void printTable(List<String> headers, List<List<String>> rows, PrintStream out) {
        int[] widths = IntStream.range(0, headers.size()).map(index -> Math.max(headers.get(index).length(),
                rows.stream().mapToInt(row -> row.get(index).length()).max().orElse(0))).toArray();
        String header = tableLine(headers, widths);
        String separator = "─".repeat(header.length());

        out.println(separator);
        out.println(header);
        out.println(separator);
        rows.forEach(row -> out.println(tableLine(row, widths)));
        out.println(separator);
    }

    private String tableLine(List<String> cells, int[] widths) {
        return IntStream.range(0, cells.size())
                .mapToObj(index -> cells.get(index) + " ".repeat(widths[index] - cells.get(index).length()))
                .collect(Collectors.joining(" | "));
    }
}
