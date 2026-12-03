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
import java.util.Comparator;
import java.util.HashMap;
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
    private static final AnsiFormat LIGHT_BAR_TEXT = AnsiFormat.BRIGHT_WHITE.compose(AnsiFormat.BOLD);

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

        List<Column> columns = timeline(result);
        Map<Long, Integer> columnIndices = new HashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            columnIndices.put(columns.get(i).start(), i);
        }
        columnIndices.put(result.totalTime(), columns.size());

        Map<OperationUnit, NavigableMap<Integer, Span>> rows = new LinkedHashMap<>();
        for (OperationUnit unit : result.units()) {
            rows.put(unit, new TreeMap<>());
        }
        List<ScheduledOperation> executions = result.scheduledOperations().stream()
                .sorted(Comparator.comparingLong(ScheduledOperation::startTime)).toList();
        for (ScheduledOperation execution : executions) {
            int start = columnIndices.get(execution.startTime());
            int end = columnIndices.get(execution.endTime());
            var row = rows.get(execution.unit());
            var previous = row.lastEntry();
            boolean darker = previous != null && previous.getValue().end() == start && !previous.getValue().darker();
            row.put(start, new Span(start, end, Operation.label(execution.operation().id()), darker));
        }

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
            printSection(columns.subList(first, end), first, rows, labelWidth, cellWidth, out);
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
        int width = 8;
        for (Column column : columns) {
            width = Math.max(width, column.label().length() + 2);
        }
        for (ScheduledOperation execution : result.scheduledOperations()) {
            width = Math.max(width, Operation.label(execution.operation().id()).length() + 4);
        }
        return width;
    }

    private void printSection(List<Column> columns, int first, Map<OperationUnit, NavigableMap<Integer, Span>> rows,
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
            int sectionEnd = first + columns.size();
            int column = first;
            while (column < sectionEnd) {
                var entry = row.getValue().floorEntry(column);
                if (entry == null || entry.getValue().end() <= column) {
                    out.print(style(center(IDLE, cellWidth, " "), GRID));
                    column++;
                } else {
                    Span span = entry.getValue();
                    int end = Math.min(span.end(), sectionEnd);
                    out.print(bar(span.segment(column, end, cellWidth), unit.type(), span.darker()));
                    column = end;
                }
            }
            out.println();
        }
        out.println(style(horizontal + "┴" + "─".repeat(cellWidth * columns.size()), GRID));
    }

    private void printLegend(PrintStream out) {
        if (useColor) {
            out.print(bar(" + ", OperationType.ADDITION, false) + " додавання   "
                    + bar(" - ", OperationType.SUBTRACTION, false) + " віднімання   "
                    + bar(" * ", OperationType.MULTIPLICATION, false) + " множення   "
                    + bar(" / ", OperationType.DIVISION, false) + " ділення   ");
        }
        out.println(style(IDLE, GRID) + " простій");
    }

    private String bar(String text, OperationType type, boolean darker) {
        AnsiFormat background = OperationColor.forType(type).background(darker);
        AnsiFormat foreground = darker && type != OperationType.SUBTRACTION ? LIGHT_BAR_TEXT : BAR_TEXT;
        return style(text, background.compose(foreground));
    }

    private String style(String text, AnsiFormat format) {
        return useColor ? ConsoleText.of(text).format(format).ansi() : text;
    }

    private static String center(String text, int width, String padding) {
        int available = width - text.length();
        int leading = available / 2;
        return padding.repeat(leading) + text + padding.repeat(available - leading);
    }

    private record Span(int start, int end, String label, boolean darker) {
        String segment(int from, int to, int cellWidth) {
            int width = (to - from) * cellWidth;
            int middle = start + (end - start - 1) / 2;
            return center(from <= middle && middle < to ? label : "", width, " ");
        }
    }

    private record Column(long start, long end) {
        String label() {
            long firstTick = start + 1;
            return firstTick == end ? Long.toString(end) : firstTick + "–" + end;
        }
    }
}
