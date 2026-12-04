package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;
import hu.webarticum.treeprinter.text.TextUtil;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;

public final class PerformanceMetricsPrinter {
    private static final int LOAD_BAR_WIDTH = 10;
    private static final int COMPARISON_LABEL_WIDTH = 27;

    private static final String OPTIMALITY_LABEL = "Оптимальність розкладу";
    private static final String BUSY_HEADER = "Зайнято, такти";
    private static final String IDLE_HEADER = "Простій, такти";
    private static final String UNDEFINED = "—";

    private static final String SPEEDUP_FORMAT = "%.2f×";
    private static final String PERCENT_FORMAT = "%.2f %%";

    private final boolean useColor = System.getenv().getOrDefault("NO_COLOR", "").isEmpty();

    public void print(PerformanceMetrics metrics, PrintStream out) {
        List<String> performance = buildPerformanceLines(metrics);
        List<String> loads = buildLoadLines(metrics);

        out.println();
        printSideBySide(performance, loads, out);

        if (metrics.parallelTime() == 0) {
            out.println("— показник не визначено для нульового часу виконання.");
        }
    }

    public void printScheduleComparison(List<String> operationTable, long basicTime, long criticalPathTime,
                                        String selectedScheduler, PrintStream out) {
        String[][] rows = buildComparisonRows(basicTime, criticalPathTime);

        int valueWidth = maxColumnWidth(rows, 1);
        String rowFormat = twoColumnFormat(COMPARISON_LABEL_WIDTH, valueWidth);
        String separator = "─".repeat(COMPARISON_LABEL_WIDTH + 3 + valueWidth);

        List<String> comparison = new ArrayList<>();
        comparison.add(style("Порівняння алгоритмів планування", AnsiFormat.BOLD));
        comparison.add(separator);

        for (int i = 0; i < rows.length; i++) {
            if (i == 3) {
                comparison.add(separator);
            }
            comparison.add(rowFormat.formatted(rows[i][0], rows[i][1]));
        }
        comparison.add("Для діаграми обрано " + selectedScheduler + ".");

        out.println();
        printSideBySide(operationTable, comparison, out);
    }

    private String[][] buildComparisonRows(long basicTime, long criticalPathTime) {
        long difference = basicTime - criticalPathTime;
        boolean isSlower = difference < 0;

        String timeChange = formatTicks(Math.abs(difference));
        String percentChange = basicTime == 0 ? UNDEFINED : formatPercent(Math.abs(difference) / (double) basicTime);

        return new String[][]{
                {"Алгоритм", "Час, такти"},
                {"Базовий (за ID)", Long.toString(basicTime)},
                {"За критичним шляхом", Long.toString(criticalPathTime)},
                {isSlower ? "Збільшення часу" : "Скорочення часу", timeChange},
                {isSlower ? "Погіршення" : "Покращення", percentChange}
        };
    }

    public void printFormComparison(List<FormSimulation> forms, SystemConfig config, PrintStream out) {
        String[] headers = {"Форма", "Операцій", "Крит. шлях", "T1", "Tp", "Прискорення", "Ефективність"};
        List<String[]> rows = forms.stream().map(form -> buildFormRow(form, config)).toList();

        String rowFormat = buildTableFormat(headers, rows);
        String header = rowFormat.formatted((Object[]) headers);
        String separator = "─".repeat(header.length());

        out.println("\n\n" + style("Порівняння форм ЛР-2, ЛР-3 і ЛР-4", AnsiFormat.BOLD));
        out.println("Планувальник за критичним шляхом");
        out.println(separator);
        out.println(header);
        out.println(separator);

        for (String[] row : rows) {
            out.printf((rowFormat) + "%n", (Object[]) row);
        }

        out.println(separator);
        printFormErrors(forms, out);
    }

    private String[] buildFormRow(FormSimulation form, SystemConfig config) {
        OperationGraph graph = form.graph();
        String operations = Integer.toString(graph.operations().size());

        if (form.result() == null) {
            long criticalPath = PerformanceMetrics.criticalPathTime(graph, config);
            long sequentialTime = PerformanceMetrics.sequentialTime(graph, config);

            return new String[]{
                    form.lab(), operations, Long.toString(criticalPath), Long.toString(sequentialTime),
                    UNDEFINED, UNDEFINED, UNDEFINED
            };
        }

        PerformanceMetrics metrics = PerformanceMetrics.calculate(graph, form.result());

        return new String[]{
                form.lab(), operations, Long.toString(metrics.criticalPathTime()),
                Long.toString(metrics.sequentialTime()), Long.toString(metrics.parallelTime()),
                formatSpeedup(metrics.speedup()), formatPercent(metrics.efficiency())
        };
    }

    private void printFormErrors(List<FormSimulation> forms, PrintStream out) {
        for (FormSimulation form : forms) {
            if (form.error() != null) {
                out.printf("%s — не вдалося спланувати виконання: %s%n", form.lab(), form.error());
            }
        }
    }

    private List<String> buildPerformanceLines(PerformanceMetrics metrics) {
        String[][] rows = {
                {"Послідовний час (T1)", formatTicks(metrics.sequentialTime())},
                {"Паралельний час (Tp)", formatTicks(metrics.parallelTime())},
                {"Довжина критичного шляху", formatTicks(metrics.criticalPathTime())},
                {"Економія часу ((T1 − Tp) / T1)", formatPercent(metrics.timeSavings())},
                {"Прискорення (T1 / Tp)", formatSpeedup(metrics.speedup())},
                {"Ефективність (S / P, P = " + metrics.unitLoads().size() + ")", formatPercent(metrics.efficiency())}
        };

        String status = optimalityStatus(metrics);

        int labelWidth = Math.max(OPTIMALITY_LABEL.length(), maxColumnWidth(rows, 0));
        int valueWidth = Math.max(status.length(), maxColumnWidth(rows, 1));

        String rowFormat = twoColumnFormat(labelWidth, valueWidth);
        String separator = "─".repeat(labelWidth + 3 + valueWidth);

        List<String> lines = new ArrayList<>();
        lines.add(style("Показники продуктивності", AnsiFormat.BOLD));
        lines.add(separator);

        for (String[] row : rows) {
            lines.add(rowFormat.formatted(row[0], row[1]));
        }

        lines.add(separator);
        lines.add(formatOptimalityLine(metrics, status, rowFormat));

        return lines;
    }

    private String optimalityStatus(PerformanceMetrics metrics) {
        if (metrics.reachesCriticalPath()) {
            return "Підтверджено";
        }

        long difference = metrics.parallelTime() - metrics.criticalPathTime();
        return "Не підтверджено (+" + formatTicks(difference) + ")";
    }

    private String formatOptimalityLine(PerformanceMetrics metrics, String status, String rowFormat) {
        String line = rowFormat.formatted(OPTIMALITY_LABEL, status);
        String prefix = line.substring(0, line.length() - status.length());
        AnsiFormat color = metrics.reachesCriticalPath() ? AnsiFormat.BRIGHT_GREEN : AnsiFormat.BRIGHT_YELLOW;

        return prefix + style(status, color);
    }

    private List<String> buildLoadLines(PerformanceMetrics metrics) {
        String totalIdle = metrics.totalIdleTime().toString();

        int nameWidth = Math.max(6, metrics.unitLoads().stream()
                .mapToInt(load -> load.unit().getName().length()).max().orElse(0));

        int busyWidth = Math.max(BUSY_HEADER.length(), Long.toString(metrics.sequentialTime()).length());
        int idleWidth = Math.max(IDLE_HEADER.length(), totalIdle.length());

        String ticksFormat = "%-" + nameWidth + "s   %" + busyWidth + "s   %" + idleWidth + "s";
        String rowFormat = ticksFormat + "   %s %8s";
        String separator = "─".repeat(nameWidth + busyWidth + idleWidth + LOAD_BAR_WIDTH + 18);

        List<String> lines = new ArrayList<>();
        lines.add(style("Завантаженість операційних блоків", AnsiFormat.BOLD));
        lines.add(separator);
        lines.add(ticksFormat.formatted("Блок", BUSY_HEADER, IDLE_HEADER) + "   Завантаженість");
        lines.add(separator);

        for (PerformanceMetrics.UnitLoad load : metrics.unitLoads()) {
            lines.add(formatUnitLoad(metrics, load, rowFormat));
        }

        lines.add(separator);
        lines.add(formatTotalLoad(metrics, ticksFormat));

        return lines;
    }

    private String formatUnitLoad(PerformanceMetrics metrics, PerformanceMetrics.UnitLoad load, String rowFormat) {
        OptionalDouble utilization = metrics.utilization(load);
        AnsiFormat foreground = OperationColor.forType(load.unit().type()).foreground();

        String bar = loadBar(utilization.orElse(0), foreground, AnsiFormat.NONE);

        return rowFormat.formatted(load.unit().getName(), load.busyTime(), metrics.idleTime(load),
                bar, formatPercent(utilization));
    }

    private String formatTotalLoad(PerformanceMetrics metrics, String ticksFormat) {
        OptionalDouble efficiency = metrics.efficiency();

        String total = ticksFormat.formatted("Разом", metrics.sequentialTime(), metrics.totalIdleTime());
        String bar = loadBar(efficiency.orElse(0), AnsiFormat.WHITE, AnsiFormat.BOLD);
        String percentage = "%8s".formatted(formatPercent(efficiency));

        return style(total, AnsiFormat.BOLD) + "   " + bar + " " + style(percentage, AnsiFormat.BOLD);
    }

    private void printSideBySide(List<String> leftLines, List<String> rightLines, PrintStream out) {
        int width = leftLines.stream().mapToInt(this::visibleLength).max().orElse(0);
        int rowCount = Math.max(leftLines.size(), rightLines.size());

        for (int i = 0; i < rowCount; i++) {
            String left = i < leftLines.size() ? leftLines.get(i) : "";
            String right = i < rightLines.size() ? rightLines.get(i) : "";
            String padding = " ".repeat(width - visibleLength(left));

            out.println((left + padding + "   │   " + right).stripTrailing());
        }
    }

    private String buildTableFormat(String[] headers, List<String[]> rows) {
        int firstWidth = headers[0].length();

        for (String[] row : rows) {
            firstWidth = Math.max(firstWidth, row[0].length());
        }

        StringBuilder format = new StringBuilder("%-" + firstWidth + "s");

        for (int column = 1; column < headers.length; column++) {
            int width = Math.max(4, headers[column].length());

            for (String[] row : rows) {
                width = Math.max(width, row[column].length());
            }

            format.append("   %").append(width).append('s');
        }

        return format.toString();
    }

    private int maxColumnWidth(String[][] rows, int column) {
        return Arrays.stream(rows).mapToInt(row -> row[column].length()).max().orElse(0);
    }

    private String twoColumnFormat(int labelWidth, int valueWidth) {
        return "%-" + labelWidth + "s   %" + valueWidth + "s";
    }

    private int visibleLength(String text) {
        return TextUtil.ansiToPlain(text).length();
    }

    private String loadBar(double utilization, AnsiFormat filledColor, AnsiFormat emphasis) {
        int filled = (int) Math.round(utilization * LOAD_BAR_WIDTH);

        return style("█".repeat(filled), filledColor.compose(emphasis))
                + style("░".repeat(LOAD_BAR_WIDTH - filled), AnsiFormat.BRIGHT_BLACK.compose(emphasis));
    }

    private String style(String text, AnsiFormat format) {
        return useColor && !text.isEmpty() ? ConsoleText.of(text).format(format).ansi() : text;
    }

    private String formatSpeedup(OptionalDouble speedup) {
        return speedup.isPresent() ? SPEEDUP_FORMAT.formatted(speedup.getAsDouble()) : UNDEFINED;
    }

    private String formatPercent(OptionalDouble ratio) {
        return ratio.isPresent() ? formatPercent(ratio.getAsDouble()) : UNDEFINED;
    }

    private String formatPercent(double ratio) {
        return PERCENT_FORMAT.formatted(ratio * 100);
    }

    private String formatTicks(long time) {
        long lastDigit = time % 10;
        long lastTwo = time % 100;

        if (lastTwo >= 11 && lastTwo <= 14) {
            return time + " тактів";
        }

        if (lastDigit == 1) {
            return time + " такт";
        }

        if (lastDigit >= 2 && lastDigit <= 4) {
            return time + " такти";
        }

        return time + " тактів";
    }

    public record FormSimulation(String lab, OperationGraph graph, SimulationResult result, String error) {
    }
}