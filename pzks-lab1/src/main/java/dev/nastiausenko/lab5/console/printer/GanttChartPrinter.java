package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.simulation.OperationUnit;
import dev.nastiausenko.lab5.simulation.ScheduledOperation;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.TreeSet;

public final class GanttChartPrinter {
    private static final int MAX_INDIVIDUAL_TICKS = 48;
    private static final int CONSOLE_WIDTH = 160;
    private static final int MIN_CELL_WIDTH = 8;

    private static final String IDLE = "—";
    private static final AnsiFormat GRID = AnsiFormat.BRIGHT_BLACK;
    private static final AnsiFormat BAR_TEXT = AnsiFormat.BLACK;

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
            printEmptyChart(result, out);
            return;
        }

        List<Column> columns = buildTimeline(result);
        Map<OperationUnit, NavigableMap<Integer, Span>> rows = buildRows(result, columns);
        ChartLayout layout = calculateLayout(result, columns);

        if (result.totalTime() > MAX_INDIVIDUAL_TICKS) {
            out.println("Сусідні такти зі сталим розкладом показано як діапазони.");
        }

        boolean hasFunctionUnits = result.units().stream().anyMatch(unit -> unit.type() == OperationType.FUNCTION);
        printLegend(out, hasFunctionUnits);

        for (int first = 0; first < columns.size(); first += layout.columnsPerSection()) {
            int end = Math.min(first + layout.columnsPerSection(), columns.size());
            out.println();
            printSection(columns.subList(first, end), first, rows, layout, out);
        }
    }

    private void printEmptyChart(SimulationResult result, PrintStream out) {
        String message = result.scheduledOperations().isEmpty()
                ? "Операцій для відображення немає."
                : "Усі операції завершилися за 0 тактів.";

        out.println(message);
    }

    private List<Column> buildTimeline(SimulationResult result) {
        if (result.totalTime() <= MAX_INDIVIDUAL_TICKS) {
            return buildIndividualTimeline(result.totalTime());
        }

        return buildCompressedTimeline(result);
    }

    private List<Column> buildIndividualTimeline(long totalTime) {
        List<Column> columns = new ArrayList<>();

        for (long time = 0; time < totalTime; time++) {
            columns.add(new Column(time, time + 1));
        }

        return columns;
    }

    private List<Column> buildCompressedTimeline(SimulationResult result) {
        TreeSet<Long> boundaries = new TreeSet<>();
        boundaries.add(0L);
        boundaries.add(result.totalTime());

        for (ScheduledOperation execution : result.scheduledOperations()) {
            if (execution.startTime() < execution.endTime()) {
                boundaries.add(execution.startTime());
                boundaries.add(execution.endTime());
            }
        }

        List<Column> columns = new ArrayList<>();
        long start = boundaries.first();

        for (long end : boundaries.tailSet(start, false)) {
            columns.add(new Column(start, end));
            start = end;
        }

        return columns;
    }

    private Map<Long, Integer> buildColumnIndices(List<Column> columns, long totalTime) {
        Map<Long, Integer> indices = new HashMap<>();

        for (int i = 0; i < columns.size(); i++) {
            indices.put(columns.get(i).start(), i);
        }

        indices.put(totalTime, columns.size());
        return indices;
    }

    private Map<OperationUnit, NavigableMap<Integer, Span>> buildRows(SimulationResult result, List<Column> columns) {
        Map<Long, Integer> indices = buildColumnIndices(columns, result.totalTime());
        Map<OperationUnit, NavigableMap<Integer, Span>> rows = new LinkedHashMap<>();

        for (OperationUnit unit : result.units()) {
            rows.put(unit, new TreeMap<>());
        }

        for (ScheduledOperation execution : result.scheduledOperations()) {
            if (execution.startTime() == execution.endTime()) {
                continue;
            }

            int start = indices.get(execution.startTime());
            int end = indices.get(execution.endTime());
            String label = Operation.label(execution.operation().id());

            rows.get(execution.unit()).put(start, new Span(start, end, label));
        }

        return rows;
    }

    private ChartLayout calculateLayout(SimulationResult result, List<Column> columns) {
        int maxUnitName = result.units().stream().mapToInt(unit -> unit.getName().length()).max().orElse(0);
        int labelWidth = Math.max("Такт".length(), maxUnitName) + 2;
        int cellWidth = calculateCellWidth(result, columns);
        int columnsPerSection = Math.max(1, (CONSOLE_WIDTH - labelWidth - 1) / cellWidth);

        return new ChartLayout(labelWidth, cellWidth, columnsPerSection);
    }

    private int calculateCellWidth(SimulationResult result, List<Column> columns) {
        int width = MIN_CELL_WIDTH;

        for (Column column : columns) {
            width = Math.max(width, column.label().length() + 2);
        }

        for (ScheduledOperation execution : result.scheduledOperations()) {
            width = Math.max(width, Operation.label(execution.operation().id()).length() + 4);
        }

        return width;
    }

    private void printSection(List<Column> columns, int first, Map<OperationUnit, NavigableMap<Integer, Span>> rows,
                              ChartLayout layout, PrintStream out) {
        printHeader(columns, layout, out);

        int sectionEnd = first + columns.size();

        for (var row : rows.entrySet()) {
            printRow(row.getKey(), row.getValue(), first, sectionEnd, layout, out);
        }

        printFooter(columns.size(), layout, out);
    }

    private void printHeader(List<Column> columns, ChartLayout layout, PrintStream out) {
        printRowLabel("Такт", layout, out);

        for (Column column : columns) {
            out.print(style(center(column.label(), layout.cellWidth(), " "), AnsiFormat.BOLD));
        }

        out.println();

        String horizontal = "─".repeat(layout.labelWidth());
        String grid = center("┬", layout.cellWidth(), "─").repeat(columns.size());

        out.println(style(horizontal + "┼" + grid, GRID));
    }

    private void printRow(OperationUnit unit, NavigableMap<Integer, Span> spans, int first, int sectionEnd,
                          ChartLayout layout, PrintStream out) {
        printRowLabel(unit.getName(), layout, out);

        int column = first;

        while (column < sectionEnd) {
            var entry = spans.floorEntry(column);

            if (entry == null || entry.getValue().end() <= column) {
                out.print(style(center(IDLE, layout.cellWidth(), " "), GRID));
                column++;
                continue;
            }

            Span span = entry.getValue();
            int end = Math.min(span.end(), sectionEnd);
            String segment = span.segment(column, end, layout.cellWidth());

            if (hasAdjacentPreviousSpan(spans, span, column)) {
                segment = "│" + segment.substring(1);
            }

            out.print(bar(segment, unit.type()));
            column = end;
        }

        out.println();
    }

    private boolean hasAdjacentPreviousSpan(NavigableMap<Integer, Span> spans, Span span, int column) {
        if (column != span.start()) {
            return false;
        }

        var previous = spans.lowerEntry(column);
        return previous != null && previous.getValue().end() == column;
    }

    private void printRowLabel(String label, ChartLayout layout, PrintStream out) {
        String format = "%-" + layout.labelWidth() + "s";
        out.print(style(format.formatted(label), AnsiFormat.BOLD) + style("│", GRID));
    }

    private void printFooter(int columnCount, ChartLayout layout, PrintStream out) {
        String horizontal = "─".repeat(layout.labelWidth());
        String grid = "─".repeat(layout.cellWidth() * columnCount);

        out.println(style(horizontal + "┴" + grid, GRID));
    }

    private void printLegend(PrintStream out, boolean hasFunctionUnits) {
        if (useColor) {
            printLegendItem(out, OperationType.ADDITION, " + ", "додавання");
            printLegendItem(out, OperationType.SUBTRACTION, " - ", "віднімання");
            printLegendItem(out, OperationType.MULTIPLICATION, " * ", "множення");
            printLegendItem(out, OperationType.DIVISION, " / ", "ділення");

            if (hasFunctionUnits) {
                printLegendItem(out, OperationType.FUNCTION, " FUNC ", "функції");
            }
        }

        out.println(style(IDLE, GRID) + " простій");
    }

    private void printLegendItem(PrintStream out, OperationType type, String symbol, String description) {
        out.print(bar(symbol, type) + " " + description + "   ");
    }

    private String bar(String text, OperationType type) {
        return style(text, OperationColor.forType(type).background().compose(BAR_TEXT));
    }

    private String style(String text, AnsiFormat format) {
        return useColor ? ConsoleText.of(text).format(format).ansi() : text;
    }

    private static String center(String text, int width, String padding) {
        int available = width - text.length();
        int leading = available / 2;

        return padding.repeat(leading) + text + padding.repeat(available - leading);
    }

    private record ChartLayout(int labelWidth, int cellWidth, int columnsPerSection) {
    }

    private record Span(int start, int end, String label) {
        String segment(int from, int to, int cellWidth) {
            int width = (to - from) * cellWidth;
            int middle = start + (end - start - 1) / 2;
            boolean containsMiddle = from <= middle && middle < to;

            return center(containsMiddle ? label : "", width, " ");
        }
    }

    private record Column(long start, long end) {
        String label() {
            long firstTick = start + 1;
            return firstTick == end ? Long.toString(end) : firstTick + "–" + end;
        }
    }
}