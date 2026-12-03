package dev.nastiausenko.lab5.printer;

import dev.nastiausenko.lab5.model.Operation;
import dev.nastiausenko.lab5.model.OperationType;
import dev.nastiausenko.lab5.model.OperationUnit;
import dev.nastiausenko.lab5.model.ScheduledOperation;
import dev.nastiausenko.lab5.model.SimulationResult;
import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.TreeSet;

public final class GanttChartPrinter {
    private static final int MAX_INDIVIDUAL_TICKS = 48;
    private static final int CONSOLE_WIDTH = 90;
    private static final String IDLE = "—";
    private static final AnsiFormat GRID = AnsiFormat.BRIGHT_BLACK;
    private static final AnsiFormat BAR_TEXT = AnsiFormat.BLACK.compose(AnsiFormat.BOLD);

    private final boolean useColor;

    public GanttChartPrinter() {
        this(System.getenv().getOrDefault("NO_COLOR", "").isEmpty());
    }

    GanttChartPrinter(boolean useColor) {
        this.useColor = useColor;
    }

    public void print(SimulationResult result, PrintStream out) {
        out.println("\n" + style("Діаграма Ганта", AnsiFormat.BOLD));
        if (result.totalTime() == 0) {
            out.println("Операцій для відображення немає.");
            return;
        }

        Map<OperationUnit, NavigableMap<Long, ScheduledOperation>> rows = new LinkedHashMap<>();
        for (OperationUnit unit : result.units()) {
            rows.put(unit, new TreeMap<>());
        }
        for (ScheduledOperation execution : result.scheduledOperations()) {
            rows.get(execution.unit()).put(execution.startTime(), execution);
        }

        List<Column> columns = timeline(result);
        if (result.totalTime() > MAX_INDIVIDUAL_TICKS) {
            out.println("Сусідні такти зі сталим розкладом показано як діапазони.");
        }
        printLegend(out);
        int labelWidth = rows.keySet().stream().mapToInt(unit -> unit.getName().length()).max().orElse(0);
        labelWidth = Math.max("Такт".length(), labelWidth) + 2;
        int cellWidth = cellWidth(result, columns);
        int columnsPerSection = Math.max(1, (CONSOLE_WIDTH - labelWidth - 1) / cellWidth);

        for (int first = 0; first < columns.size(); first += columnsPerSection) {
            int end = Math.min(first + columnsPerSection, columns.size());
            out.println();
            printSection(columns.subList(first, end), rows, labelWidth, cellWidth, out);
        }
    }

    private List<Column> timeline(SimulationResult result) {
        List<Column> columns = new ArrayList<>();
        if (result.totalTime() <= MAX_INDIVIDUAL_TICKS) {
            for (long time = 0; time < result.totalTime(); time++) {
                columns.add(new Column(time, time + 1));
            }
            return columns;
        }

        TreeSet<Long> boundaries = new TreeSet<>();
        boundaries.add(result.totalTime());
        for (ScheduledOperation execution : result.scheduledOperations()) {
            boundaries.add(execution.startTime());
            boundaries.add(execution.endTime());
        }
        long start = 0;
        for (long end : boundaries) {
            if (start < end) {
                columns.add(new Column(start, end));
                start = end;
            }
        }
        return columns;
    }

    private int cellWidth(SimulationResult result, List<Column> columns) {
        int width = 4;
        for (Column column : columns) {
            width = Math.max(width, column.label().length());
        }
        for (ScheduledOperation execution : result.scheduledOperations()) {
            width = Math.max(width, Operation.label(execution.operation().id()).length());
        }
        return width + 2;
    }

    private void printSection(List<Column> columns, Map<OperationUnit, NavigableMap<Long, ScheduledOperation>> rows,
                              int labelWidth, int cellWidth, PrintStream out) {
        String labelFormat = "%-" + labelWidth + "s";
        String divider = style("│", GRID);
        String horizontal = "─".repeat(labelWidth);

        out.print(style(labelFormat.formatted("Такт"), AnsiFormat.BOLD) + divider);
        for (Column column : columns) {
            out.print(style(center(column.label(), cellWidth, " "), AnsiFormat.BOLD));
        }
        out.println();
        out.println(style(horizontal + "┼" + center("┬", cellWidth, "─").repeat(columns.size()), GRID));
        for (var row : rows.entrySet()) {
            OperationUnit unit = row.getKey();
            out.print(style(labelFormat.formatted(unit.getName()), AnsiFormat.BOLD) + divider);
            ScheduledOperation previous = null;
            for (Column column : columns) {
                var entry = row.getValue().floorEntry(column.start());
                ScheduledOperation current = entry != null && column.start() < entry.getValue().endTime()
                        ? entry.getValue() : null;
                if (current == null) {
                    out.print(style(center(IDLE, cellWidth, " "), GRID));
                } else {
                    String cell = center(Operation.label(current.operation().id()), cellWidth, " ");
                    if (current != previous) {
                        out.print(" ");
                        cell = cell.substring(1);
                    }
                    out.print(bar(cell, unit.type()));
                }
                previous = current;
            }
            out.println();
        }
        out.println(style(horizontal + "┴" + "─".repeat(cellWidth * columns.size()), GRID));
    }

    private void printLegend(PrintStream out) {
        if (useColor) {
            out.print(bar(" + ", OperationType.ADDITION) + " додавання   "
                    + bar(" - ", OperationType.SUBTRACTION) + " віднімання   "
                    + bar(" * ", OperationType.MULTIPLICATION) + " множення   "
                    + bar(" / ", OperationType.DIVISION) + " ділення   ");
        }
        out.println(style(IDLE, GRID) + " простій");
    }

    private String bar(String text, OperationType type) {
        AnsiFormat background = switch (type) {
            case ADDITION -> AnsiFormat.BG_BRIGHT_BLUE;
            case SUBTRACTION -> AnsiFormat.BG_BRIGHT_YELLOW;
            case MULTIPLICATION -> AnsiFormat.BG_BRIGHT_GREEN;
            case DIVISION -> AnsiFormat.BG_BRIGHT_MAGENTA;
        };
        return style(text, background.compose(BAR_TEXT));
    }

    private String style(String text, AnsiFormat format) {
        return useColor ? ConsoleText.of(text).format(format).ansi() : text;
    }

    private String center(String text, int width, String padding) {
        int available = width - text.length();
        int leading = available / 2;
        return padding.repeat(leading) + text + padding.repeat(available - leading);
    }

    private record Column(long start, long end) {
        String label() {
            long firstTick = start + 1;
            return firstTick == end ? Long.toString(end) : firstTick + "–" + end;
        }
    }
}
