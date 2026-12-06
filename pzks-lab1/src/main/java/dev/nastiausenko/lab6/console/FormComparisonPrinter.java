package dev.nastiausenko.lab6.console;

import dev.nastiausenko.console.ConsoleLayout;
import dev.nastiausenko.console.ConsoleStyle;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab6.ExpressionForm;
import dev.nastiausenko.lab6.ExpressionFormCollector;
import dev.nastiausenko.lab6.FormEvaluation;
import dev.nastiausenko.lab6.FormSearchResult;
import dev.nastiausenko.lab6.FormSource;
import hu.webarticum.treeprinter.text.AnsiFormat;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static dev.nastiausenko.console.ConsoleFormat.*;

public final class FormComparisonPrinter {
    private static final int HISTOGRAM_WIDTH = 20;

    private static final List<String> METRIC_HEADERS =
            List.of("Операцій", "Крит. шлях", "T1", "Tp", "S", "η");

    private final ConsoleStyle style = new ConsoleStyle();
    private final ConsoleLayout layout = new ConsoleLayout(style);

    public void print(ExpressionFormCollector.Result collected, FormSearchResult result,
                      SystemConfig config, PrintStream out) {
        Objects.requireNonNull(collected, "Зібрану множину форм не задано");
        Objects.requireNonNull(result, "Результат дослідження не задано");
        Objects.requireNonNull(config, "Конфігурацію системи не задано");
        Objects.requireNonNull(out, "Потік виведення не задано");

        printStatistics(collected, result, out);
        printGenerationWarning(collected, result, out);
        printTimeDistribution(result, out);
        printBestForm(result, out);
        printBaselineComparison(result, config, out);
        printSummary(result, config, out);
    }

    private void printStatistics(ExpressionFormCollector.Result collected,
                                 FormSearchResult result, PrintStream out) {
        out.println();
        layout.columns(buildGenerationLines(collected), buildSimulationLines(result), out);
    }

    private List<String> buildGenerationLines(ExpressionFormCollector.Result collected) {
        long lab3Count = countSource(collected, FormSource.LAB3_GENERATED);
        long lab4Count = countSource(collected, FormSource.LAB4_GENERATED);
        long candidates = collected.forms().stream().mapToLong(form -> form.sources().size()).sum();
        long unique = collected.forms().size();

        List<List<String>> rows = List.of(
                List.of("ЛР-3", Long.toString(lab3Count)),
                List.of("ЛР-4", Long.toString(lab4Count)),
                List.of("Усього кандидатів", Long.toString(candidates)),
                List.of("Повторних форм", Long.toString(candidates - unique)),
                List.of("Унікальних форм", Long.toString(unique)));

        List<String> lines = layout.keyValues("Генерація еквівалентних форм", rows);

        lines.add(4, "");
        lines.add(lines.size() - 1, lines.get(1));

        int last = lines.size() - 1;
        lines.set(last, style.apply(lines.get(last), ConsoleStyle.TABLE_HEADER));

        return lines;
    }

    private List<String> buildSimulationLines(FormSearchResult result) {
        long total = result.evaluations().size();
        long successful = result.evaluations().stream().filter(FormEvaluation::successful).count();
        long failed = total - successful;

        String minimumTime = result.bestForms().isEmpty() ? UNDEFINED
                : ticks(result.bestForms().get(0).metrics().parallelTime());

        List<List<String>> rows = List.of(
                List.of("Успішно", simulationBar(successful, total, ConsoleStyle.SUCCESS)),
                List.of("Невдало", simulationBar(failed, total, ConsoleStyle.ERROR)),
                List.of("Мінімальний Tp", minimumTime),
                List.of("Форм із мінімальним Tp", Integer.toString(result.bestForms().size())));

        List<String> lines = layout.keyValues("Результати моделювання", rows);
        lines.add(4, "");

        return lines;
    }

    private String simulationBar(long count, long total, AnsiFormat color) {
        double ratio = total == 0 ? 0 : count / (double) total;
        String percentage = total == 0 ? UNDEFINED : percent(ratio);

        return layout.loadBar(ratio, color)
                + ConsoleStyle.CELL_GAP
                + layout.pad(Long.toString(count), 4, true)
                + ConsoleStyle.CELL_GAP
                + layout.pad(percentage, 8, true);
    }

    private long countSource(ExpressionFormCollector.Result collected, FormSource source) {
        return collected.forms().stream().filter(form -> form.sources().contains(source)).count();
    }

    private void printGenerationWarning(ExpressionFormCollector.Result collected,
                                        FormSearchResult result, PrintStream out) {
        if (!collected.truncated() && !result.truncated()) {
            return;
        }

        List<String> limitedLabs = new ArrayList<>();

        if (collected.lab3Truncated()) {
            limitedLabs.add("ЛР-3");
        }

        if (collected.lab4Truncated()) {
            limitedLabs.add("ЛР-4");
        }

        String message = limitedLabs.isEmpty()
                ? "Досягнуто обмеження генерації."
                : "Досягнуто обмеження генерації " + String.join(", ", limitedLabs) + ".";

        out.println("\n" + style.apply(message, ConsoleStyle.WARNING));
        out.println("Результати стосуються дослідженої множини форм.");
    }

    private void printTimeDistribution(FormSearchResult result, PrintStream out) {
        style.heading("Розподіл форм за паралельним часом", out);

        Map<Long, Long> distribution = result.evaluations().stream()
                .filter(FormEvaluation::successful)
                .collect(Collectors.groupingBy(
                        evaluation -> evaluation.metrics().parallelTime(),
                        TreeMap::new,
                        Collectors.counting()));

        if (distribution.isEmpty()) {
            out.println("Немає успішно промодельованих форм.");
            return;
        }

        long maximum = distribution.values().stream().mapToLong(Long::longValue).max().orElse(1);
        long total = distribution.values().stream().mapToLong(Long::longValue).sum();
        long minimumTime = distribution.keySet().iterator().next();

        int timeWidth = Math.max(layout.width("Tp, такти"),
                distribution.keySet().stream().mapToInt(time -> Long.toString(time).length()).max().orElse(0));

        int countWidth = Math.max(4, Long.toString(total).length());
        int distributionWidth = HISTOGRAM_WIDTH + ConsoleStyle.CELL_GAP.length() + countWidth;
        int tableWidth = timeWidth + ConsoleStyle.CELL_GAP.length() + distributionWidth;

        String header = layout.pad("Tp, такти", timeWidth, false)
                + ConsoleStyle.CELL_GAP + "Кількість форм";

        out.println(style.apply(header, ConsoleStyle.TABLE_HEADER));
        out.println(layout.rule(tableWidth));

        for (var entry : distribution.entrySet()) {
            long time = entry.getKey();
            long count = entry.getValue();

            AnsiFormat color = time == minimumTime
                    ? ConsoleStyle.SUCCESS : AnsiFormat.BRIGHT_BLUE;

            String bar = layout.histogramBar(count / (double) maximum, HISTOGRAM_WIDTH, color);

            String timeCell = layout.pad(Long.toString(time), timeWidth, false);
            String countCell = layout.pad(Long.toString(count), countWidth, true);

            if (time == minimumTime) {
                timeCell = style.apply(timeCell, ConsoleStyle.BEST);
                countCell = style.apply(countCell, ConsoleStyle.BEST);
            }

            out.println(timeCell + ConsoleStyle.CELL_GAP
                    + bar + ConsoleStyle.CELL_GAP + countCell);
        }

        out.println(layout.rule(tableWidth));

        String totalLine = layout.pad("Усього", tableWidth - countWidth, false)
                + layout.pad(Long.toString(total), countWidth, true);

        out.println(style.apply(totalLine, ConsoleStyle.TABLE_HEADER));
    }

    private void printBestForm(FormSearchResult result, PrintStream out) {
        if (result.bestForms().isEmpty()) {
            style.heading("Вибір найкращої форми", out);
            out.println("Найкращу форму не визначено: немає успішно промодельованих форм.");
            return;
        }

        FormEvaluation best = result.bestForms().get(0);

        String equivalentForms = result.bestForms().stream()
                .map(evaluation -> id(evaluation.form()))
                .collect(Collectors.joining(", "));

        List<List<String>> rows = List.of(
                List.of("Мінімальний час виконання", ticks(best.metrics().parallelTime())),
                List.of("Форм із мінімальним часом", Integer.toString(result.bestForms().size())),
                List.of("Еквівалентні за Tp форми", equivalentForms),
                List.of("Обрана форма", style.apply(id(best.form()), ConsoleStyle.BEST)));

        out.println();
        layout.keyValues("Вибір найкращої форми", rows).forEach(out::println);

        out.println("\nКритерії вибору: мінімальний Tp → T1 → кількість операцій.");
    }

    private void printBaselineComparison(FormSearchResult result,
                                         SystemConfig config, PrintStream out) {
        if (result.bestForms().isEmpty()) {
            return;
        }

        FormEvaluation best = result.bestForms().get(0);

        FormEvaluation baseline = result.evaluations().stream()
                .filter(evaluation -> evaluation.form().sources().contains(FormSource.LAB2_PARALLEL))
                .findFirst().orElse(null);

        style.heading("Порівняння з початковою паралельною формою", out);

        if (baseline == null) {
            out.println("Початкової форми ЛР-2 немає серед результатів моделювання.");
            return;
        }

        List<List<String>> rows = List.of(
                prefixed(metricCells(baseline, config), "ЛР-2 (" + id(baseline.form()) + ")"),
                prefixed(metricCells(best, config), "Найкраща (" + id(best.form()) + ")"));

        layout.printTable(prefixed(METRIC_HEADERS, "Форма"), rows, 1, out);

        if (!baseline.successful()) {
            out.println("Порівняння часу неможливе: початкову форму не вдалося промоделювати.");
            return;
        }

        long initialTime = baseline.metrics().parallelTime();
        long difference = initialTime - best.metrics().parallelTime();

        OptionalDouble reduction = initialTime == 0 ? OptionalDouble.empty()
                : OptionalDouble.of(difference / (double) initialTime);

        out.printf("%nСкорочення часу виконання: %s (%s).%n", ticks(difference), percent(reduction));

        if (difference == 0) {
            out.println("Початкова паралельна форма вже має мінімальний Tp серед досліджених.");
        }
    }

    private void printSummary(FormSearchResult result, SystemConfig config, PrintStream out) {
        style.heading("Результати моделювання еквівалентних форм", out);
        out.println("Планувальник за критичним шляхом · P = " + config.getTotalUnitCount());
        out.println();

        List<String> headers = prefixed(METRIC_HEADERS, "ID", "Форма виразу");

        Set<ExpressionForm> bestForms = result.bestForms().stream()
                .map(FormEvaluation::form)
                .collect(Collectors.toSet());

        ExpressionForm selectedForm = result.bestForms().isEmpty()
                ? null : result.bestForms().get(0).form();

        List<FormEvaluation> baseline = result.evaluations().stream()
                .filter(evaluation -> belongsToBaseline(evaluation.form()))
                .toList();

        List<FormEvaluation> lab3 = result.evaluations().stream()
                .filter(evaluation -> !belongsToBaseline(evaluation.form()))
                .filter(evaluation -> belongsToLab3(evaluation.form()))
                .toList();

        List<FormEvaluation> lab4 = result.evaluations().stream()
                .filter(evaluation -> !belongsToBaseline(evaluation.form()))
                .filter(evaluation -> !belongsToLab3(evaluation.form()))
                .filter(evaluation -> belongsToLab4(evaluation.form()))
                .toList();

        List<List<String>> rows = result.evaluations().stream()
                .map(evaluation -> buildSummaryRow(evaluation, config, bestForms, selectedForm))
                .toList();

        int[] widths = layout.columnWidths(headers, rows);
        String header = layout.row(headers, widths, 2);
        int tableWidth = layout.width(header);

        out.println(style.apply(header, ConsoleStyle.TABLE_HEADER));

        printGroup("Початкова форма", baseline, config, bestForms, selectedForm, widths, tableWidth, out);
        printGroup("ЛР-3", lab3, config, bestForms, selectedForm, widths, tableWidth, out);
        printGroup("ЛР-4", lab4, config, bestForms, selectedForm, widths, tableWidth, out);

        out.println(layout.rule(tableWidth));

        printEvaluationErrors(result, out);
    }

    private void printGroup(String title, List<FormEvaluation> evaluations,
                            SystemConfig config, Set<ExpressionForm> bestForms,
                            ExpressionForm selectedForm, int[] widths, int tableWidth, PrintStream out) {
        if (evaluations.isEmpty()) {
            return;
        }

        out.println(layout.rule(tableWidth, title));

        for (FormEvaluation evaluation : evaluations) {
            List<String> cells = buildSummaryRow(evaluation, config, bestForms, selectedForm);
            out.println(layout.row(cells, widths, 2));
        }
    }

    private List<String> buildSummaryRow(FormEvaluation evaluation, SystemConfig config,
                                         Set<ExpressionForm> bestForms, ExpressionForm selectedForm) {
        ExpressionForm form = evaluation.form();
        List<String> cells = prefixed(metricCells(evaluation, config), id(form), form.expression());

        if (form.equals(selectedForm)) {
            return cells.stream()
                    .map(cell -> style.apply(cell, ConsoleStyle.BEST))
                    .toList();
        }

        if (bestForms.contains(form)) {
            cells.set(0, style.apply(cells.get(0), ConsoleStyle.SUCCESS));
            cells.set(5, style.apply(cells.get(5), ConsoleStyle.SUCCESS));
        }

        return cells;
    }

    private boolean belongsToBaseline(ExpressionForm form) {
        return form.sources().contains(FormSource.LAB2_PARALLEL);
    }

    private boolean belongsToLab3(ExpressionForm form) {
        return form.sources().contains(FormSource.LAB3_SORTED)
                || form.sources().contains(FormSource.LAB3_BALANCED)
                || form.sources().contains(FormSource.LAB3_GENERATED);
    }

    private boolean belongsToLab4(ExpressionForm form) {
        return form.sources().contains(FormSource.LAB4_BEST)
                || form.sources().contains(FormSource.LAB4_GENERATED);
    }

    private void printEvaluationErrors(FormSearchResult result, PrintStream out) {
        for (FormEvaluation evaluation : result.evaluations()) {
            if (!evaluation.successful()) {
                out.println(style.apply("%s — не вдалося промоделювати: %s".formatted(
                        id(evaluation.form()), evaluation.error()), ConsoleStyle.ERROR));
            }
        }

        boolean hasUndefinedMetrics = result.evaluations().stream()
                .anyMatch(evaluation -> !evaluation.successful()
                        || evaluation.metrics().speedup().isEmpty()
                        || evaluation.metrics().efficiency().isEmpty());

        if (hasUndefinedMetrics) {
            out.println("— позначає невизначений показник або відсутній результат моделювання.");
        }
    }

    private List<String> metricCells(FormEvaluation evaluation, SystemConfig config) {
        String operations = Integer.toString(evaluation.graph().operations().size());

        if (!evaluation.successful()) {
            return List.of(
                    operations,
                    Long.toString(PerformanceMetrics.criticalPathTime(evaluation.graph(), config)),
                    Long.toString(PerformanceMetrics.sequentialTime(evaluation.graph(), config)),
                    UNDEFINED, UNDEFINED, UNDEFINED);
        }

        PerformanceMetrics metrics = evaluation.metrics();

        return List.of(
                operations,
                Long.toString(metrics.criticalPathTime()),
                Long.toString(metrics.sequentialTime()),
                Long.toString(metrics.parallelTime()),
                speedup(metrics.speedup()),
                percent(metrics.efficiency()));
    }

    private String id(ExpressionForm form) {
        return "F" + form.id();
    }

    private List<String> prefixed(List<String> cells, String... prefix) {
        List<String> row = new ArrayList<>(List.of(prefix));
        row.addAll(cells);
        return row;
    }
}