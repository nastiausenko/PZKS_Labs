package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.console.ConsoleLayout;
import dev.nastiausenko.console.ConsoleStyle;
import dev.nastiausenko.console.OperationColor;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import hu.webarticum.treeprinter.text.AnsiFormat;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

import static dev.nastiausenko.console.ConsoleFormat.*;

public final class PerformanceMetricsPrinter {
    private static final String OPTIMALITY_LABEL = "Оптимальність розкладу";
    private static final String BUSY_HEADER = "Зайнято, такти";
    private static final String IDLE_HEADER = "Простій, такти";

    private final ConsoleStyle style = new ConsoleStyle();
    private final ConsoleLayout layout = new ConsoleLayout(style);

    public void print(PerformanceMetrics metrics, PrintStream out) {
        out.println();
        layout.columns(buildPerformanceLines(metrics), buildLoadLines(metrics), out);

        if (metrics.parallelTime() == 0) {
            out.println("— показник не визначено для нульового часу виконання.");
        }
    }

    public void printScheduleComparison(List<String> operationTable, long basicTime, long criticalPathTime,
                                        String selectedScheduler, PrintStream out) {
        List<List<String>> rows = buildComparisonRows(basicTime, criticalPathTime);
        List<String> comparison = layout.keyValues("Порівняння алгоритмів планування", rows);

        comparison.add(5, comparison.get(1));
        comparison.add("Для діаграми обрано " + selectedScheduler + ".");

        out.println();
        layout.columns(operationTable, comparison, out);
    }

    private List<List<String>> buildComparisonRows(long basicTime, long criticalPathTime) {
        long difference = basicTime - criticalPathTime;
        boolean isSlower = difference < 0;
        String percentChange = basicTime == 0 ? UNDEFINED : percent(Math.abs(difference) / (double) basicTime);

        return List.of(
                List.of("Алгоритм", "Час, такти"),
                List.of("Базовий (за ID)", Long.toString(basicTime)),
                List.of("За критичним шляхом", Long.toString(criticalPathTime)),
                List.of(isSlower ? "Збільшення часу" : "Скорочення часу", ticks(Math.abs(difference))),
                List.of(isSlower ? "Погіршення" : "Покращення", percentChange));
    }

    private List<String> buildPerformanceLines(PerformanceMetrics metrics) {
        List<List<String>> rows = List.of(
                List.of("Послідовний час (T1)", ticks(metrics.sequentialTime())),
                List.of("Паралельний час (Tp)", ticks(metrics.parallelTime())),
                List.of("Довжина критичного шляху", ticks(metrics.criticalPathTime())),
                List.of("Економія часу ((T1 − Tp) / T1)", percent(metrics.timeSavings())),
                List.of("Прискорення (T1 / Tp)", speedup(metrics.speedup())),
                List.of("Ефективність (S / P, P = " + metrics.unitLoads().size() + ")", percent(metrics.efficiency())),
                List.of(OPTIMALITY_LABEL, style.apply(optimalityStatus(metrics),
                        metrics.reachesCriticalPath() ? ConsoleStyle.SUCCESS : ConsoleStyle.WARNING)));

        List<String> lines = layout.keyValues("Показники продуктивності", rows);
        lines.add(lines.size() - 1, lines.get(1));

        return lines;
    }

    private String optimalityStatus(PerformanceMetrics metrics) {
        if (metrics.reachesCriticalPath()) {
            return "Підтверджено";
        }

        long difference = metrics.parallelTime() - metrics.criticalPathTime();
        return "Не підтверджено (+" + ticks(difference) + ")";
    }

    private List<String> buildLoadLines(PerformanceMetrics metrics) {
        List<String> headers = List.of("Блок", BUSY_HEADER, IDLE_HEADER, "Завантаженість");
        List<List<String>> rows = new ArrayList<>();

        for (PerformanceMetrics.UnitLoad load : metrics.unitLoads()) {
            OptionalDouble utilization = metrics.utilization(load);
            AnsiFormat color = OperationColor.forSymbol(load.unit().type().getSymbol()).foreground();

            rows.add(List.of(load.unit().getName(), Long.toString(load.busyTime()),
                    Long.toString(metrics.idleTime(load)), loadCell(utilization, color, AnsiFormat.NONE)));
        }

        rows.add(List.of("Разом", Long.toString(metrics.sequentialTime()), metrics.totalIdleTime().toString(),
                loadCell(metrics.efficiency(), ConsoleStyle.TOTAL_BAR, ConsoleStyle.TABLE_HEADER)));

        List<String> table = layout.table(headers, rows, 1);
        int totalIndex = table.size() - 2;

        table.set(totalIndex, style.apply(table.get(totalIndex), ConsoleStyle.TABLE_HEADER));
        table.add(totalIndex, table.get(1));

        List<String> lines = new ArrayList<>(List.of(
                style.apply("Завантаженість операційних блоків", ConsoleStyle.HEADING)));

        lines.addAll(table);

        return lines;
    }

    private String loadCell(OptionalDouble utilization, AnsiFormat color, AnsiFormat emphasis) {
        return style.loadBar(utilization.orElse(0), color, emphasis)
                + " " + style.apply(ConsoleStyle.pad(percent(utilization), 8, true), emphasis);
    }
}