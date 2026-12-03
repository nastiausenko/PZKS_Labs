package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.config.SystemConfig;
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
    private static final String OPTIMALITY_LABEL = "Оптимальність розкладу";
    private static final String BUSY_HEADER = "Зайнято, такти";
    private static final String IDLE_HEADER = "Простій, такти";
    private static final String UNDEFINED = "—";
    private static final String SPEEDUP_FORMAT = "%.2f×";
    private final boolean useColor = System.getenv().getOrDefault("NO_COLOR", "").isEmpty();

    public void printComparison(long basicTime, long criticalPathTime, PrintStream out) {
        long difference = basicTime - criticalPathTime;
        String timeChange = ticks(Math.abs(difference));
        String percentChange = basicTime == 0 ? UNDEFINED : percent(Math.abs(difference) / (double) basicTime);
        String timeHeader = "Час, такти";
        int labelWidth = 27;
        int valueWidth = Math.max(Long.toString(Math.max(basicTime, criticalPathTime)).length(),
                Math.max(timeHeader.length(), Math.max(timeChange.length(), percentChange.length())));
        String rowFormat = "%-" + labelWidth + "s   %" + valueWidth + "s";
        String separator = "─".repeat(labelWidth + 3 + valueWidth);

        out.println("\n" + color("Порівняння алгоритмів планування", AnsiFormat.BOLD));
        out.println(separator);
        out.printf((rowFormat) + "%n", "Алгоритм", timeHeader);
        out.printf((rowFormat) + "%n", "Базовий (за ID)", basicTime);
        out.printf((rowFormat) + "%n", "За критичним шляхом", criticalPathTime);
        out.println(separator);
        out.printf((rowFormat) + "%n", difference < 0 ? "Збільшення часу" : "Скорочення часу", timeChange);
        out.printf((rowFormat) + "%n", difference < 0 ? "Погіршення" : "Покращення", percentChange);
    }

    public void printFormComparison(List<FormSimulation> forms, SystemConfig config, PrintStream out) {
        String[] columns = {"Форма", "Операцій", "Крит. шлях", "T1", "Tp", "Прискорення", "Ефективність"};
        List<String[]> rows = forms.stream().map(form -> formComparisonRow(form, config)).toList();
        StringBuilder format = new StringBuilder("%-" + columns[0].length() + "s");
        for (int column = 1; column < columns.length; column++) {
            int width = Math.max(4, columns[column].length());
            for (String[] row : rows) {
                width = Math.max(width, row[column].length());
            }
            format.append("   %").append(width).append('s');
        }
        String rowFormat = format.toString();
        String header = rowFormat.formatted((Object[]) columns);
        String separator = "─".repeat(header.length());

        out.println("\n\n" + color("Порівняння форм ЛР-2, ЛР-3 і ЛР-4", AnsiFormat.BOLD));
        out.println("Планувальник за критичним шляхом");
        out.println(separator);
        out.println(header);
        out.println(separator);
        for (String[] row : rows) {
            out.printf((rowFormat) + "%n", (Object[]) row);
        }
        out.println(separator);
        for (FormSimulation form : forms) {
            if (form.error() != null) {
                out.printf("%s — не вдалося спланувати виконання: %s%n", form.lab(), form.error());
            }
        }
    }

    private String[] formComparisonRow(FormSimulation form, SystemConfig config) {
        OperationGraph graph = form.graph();
        String operations = Integer.toString(graph.operations().size());
        if (form.result() == null) {
            long criticalPath = PerformanceMetrics.criticalPathTime(graph, config);
            long sequential = PerformanceMetrics.sequentialTime(graph, config);
            return new String[]{form.lab(), operations, Long.toString(criticalPath), Long.toString(sequential),
                    UNDEFINED, UNDEFINED, UNDEFINED};
        }

        PerformanceMetrics metrics = PerformanceMetrics.calculate(graph, form.result());
        String speedup = metrics.speedup().stream().mapToObj(SPEEDUP_FORMAT::formatted).findFirst().orElse(UNDEFINED);
        String efficiency = metrics.efficiency().stream().mapToObj(this::percent).findFirst().orElse(UNDEFINED);
        return new String[]{form.lab(), operations, Long.toString(metrics.criticalPathTime()),
                Long.toString(metrics.sequentialTime()), Long.toString(metrics.parallelTime()), speedup, efficiency};
    }

    public void print(PerformanceMetrics metrics, PrintStream out) {
        List<String> performance = performanceLines(metrics);
        List<String> loads = loadLines(metrics);
        int width = performance.stream().mapToInt(line -> TextUtil.ansiToPlain(line).length()).max().orElseThrow();
        out.println();
        for (int i = 0; i < Math.max(performance.size(), loads.size()); i++) {
            String left = i < performance.size() ? performance.get(i) : "";
            String right = i < loads.size() ? loads.get(i) : "";
            String padding = " ".repeat(width - TextUtil.ansiToPlain(left).length());
            out.println((left + padding + "   │   " + right).stripTrailing());
        }
        if (metrics.parallelTime() == 0) {
            out.println("— показник не визначено для нульового часу виконання.");
        }
    }

    private List<String> performanceLines(PerformanceMetrics metrics) {
        String savings = metrics.timeSavings().stream().mapToObj(this::percent).findFirst().orElse(UNDEFINED);
        String speedup = metrics.speedup().stream().mapToObj(SPEEDUP_FORMAT::formatted)
                .findFirst().orElse(UNDEFINED);
        String efficiency = metrics.efficiency().stream().mapToObj(this::percent).findFirst().orElse(UNDEFINED);
        String[][] rows = {
                {"Послідовний час (T1)", ticks(metrics.sequentialTime())},
                {"Паралельний час (Tp)", ticks(metrics.parallelTime())},
                {"Довжина критичного шляху", ticks(metrics.criticalPathTime())},
                {"Економія часу ((T1 − Tp) / T1)", savings},
                {"Прискорення (T1 / Tp)", speedup},
                {"Ефективність (S / P, P = " + metrics.unitLoads().size() + ")", efficiency}
        };
        boolean confirmed = metrics.reachesCriticalPath();
        String status = confirmed ? "Підтверджено"
                : "Не підтверджено (+" + ticks(metrics.parallelTime() - metrics.criticalPathTime()) + ")";
        int labelWidth = Math.max(OPTIMALITY_LABEL.length(),
                Arrays.stream(rows).mapToInt(row -> row[0].length()).max().orElse(0));
        int valueWidth = Math.max(status.length(), Arrays.stream(rows).mapToInt(row -> row[1].length()).max().orElse(0));
        String rowFormat = "%-" + labelWidth + "s   %" + valueWidth + "s";
        String separator = "─".repeat(labelWidth + 3 + valueWidth);

        List<String> lines = new ArrayList<>();
        lines.add(color("Показники продуктивності", AnsiFormat.BOLD));
        lines.add(separator);
        for (String[] row : rows) {
            lines.add(rowFormat.formatted(row[0], row[1]));
        }
        lines.add(separator);
        String statusLine = rowFormat.formatted(OPTIMALITY_LABEL, status);
        if (confirmed) {
            String labelAndPadding = statusLine.substring(0, statusLine.length() - status.length());
            statusLine = labelAndPadding + color(status, AnsiFormat.BRIGHT_GREEN);
        }
        lines.add(statusLine);
        return lines;
    }

    private List<String> loadLines(PerformanceMetrics metrics) {
        String totalIdle = metrics.totalIdleTime().toString();
        int nameWidth = Math.max(6, metrics.unitLoads().stream()
                .mapToInt(load -> load.unit().getName().length()).max().orElse(0));
        int busyWidth = Math.max(BUSY_HEADER.length(), Long.toString(metrics.sequentialTime()).length());
        int idleWidth = Math.max(IDLE_HEADER.length(), totalIdle.length());
        String ticksFormat = "%-" + nameWidth + "s   %" + busyWidth + "s   %" + idleWidth + "s";
        String rowFormat = ticksFormat + "   %s %8s";
        String separator = "─".repeat(nameWidth + busyWidth + idleWidth + LOAD_BAR_WIDTH + 18);

        List<String> lines = new ArrayList<>();
        lines.add(color("Завантаженість операційних блоків", AnsiFormat.BOLD));
        lines.add(separator);
        lines.add(ticksFormat.formatted("Блок", BUSY_HEADER, IDLE_HEADER) + "   Завантаженість");
        lines.add(separator);
        for (PerformanceMetrics.UnitLoad load : metrics.unitLoads()) {
            OptionalDouble utilization = metrics.utilization(load);
            String utilizationText = utilization.stream().mapToObj(this::percent).findFirst().orElse(UNDEFINED);
            AnsiFormat color = OperationColor.forType(load.unit().type()).foreground();
            lines.add(rowFormat.formatted(load.unit().getName(), load.busyTime(), metrics.idleTime(load),
                    loadBar(utilization.orElse(0), color, AnsiFormat.NONE), utilizationText));
        }
        lines.add(separator);
        OptionalDouble efficiency = metrics.efficiency();
        String efficiencyText = efficiency.stream().mapToObj(this::percent).findFirst().orElse(UNDEFINED);
        String total = color(ticksFormat.formatted("Разом", metrics.sequentialTime(), totalIdle), AnsiFormat.BOLD);
        lines.add(total + "   " + loadBar(efficiency.orElse(0), AnsiFormat.WHITE, AnsiFormat.BOLD)
                + " " + color("%8s".formatted(efficiencyText), AnsiFormat.BOLD));
        return lines;
    }

    private String loadBar(double utilization, AnsiFormat filledColor, AnsiFormat emphasis) {
        int filled = (int) Math.round(utilization * LOAD_BAR_WIDTH);
        return color("█".repeat(filled), filledColor.compose(emphasis))
                + color("░".repeat(LOAD_BAR_WIDTH - filled), AnsiFormat.BRIGHT_BLACK.compose(emphasis));
    }

    private String color(String text, AnsiFormat format) {
        return useColor && !text.isEmpty() ? ConsoleText.of(text).format(format).ansi() : text;
    }

    private String percent(double ratio) {
        return "%.2f %%".formatted(ratio * 100);
    }

    private String ticks(long time) {
        long lastDigit = time % 10;
        long lastTwo = time % 100;
        String unit = "тактів";
        if (lastTwo < 11 || lastTwo > 14) {
            if (lastDigit == 1) {
                unit = "такт";
            } else if (lastDigit >= 2 && lastDigit <= 4) {
                unit = "такти";
            }
        }
        return time + " " + unit;
    }

    public record FormSimulation(String lab, OperationGraph graph, SimulationResult result, String error) {
    }
}
