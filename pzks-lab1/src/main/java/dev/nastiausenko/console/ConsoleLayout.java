package dev.nastiausenko.console;

import hu.webarticum.treeprinter.text.AnsiFormat;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public final class ConsoleLayout {
    private final ConsoleStyle style;

    public ConsoleLayout() {
        this(new ConsoleStyle());
    }

    public ConsoleLayout(boolean useColor) {
        this(new ConsoleStyle(useColor));
    }

    public ConsoleLayout(ConsoleStyle style) {
        this.style = Objects.requireNonNull(style, "Стиль консолі не задано");
    }

    public boolean useColor() {
        return style.useColor();
    }

    public String style(String text, AnsiFormat format) {
        return style.apply(text, format);
    }

    public int width(String text) {
        return ConsoleStyle.width(text);
    }

    public String pad(String text, int targetWidth, boolean rightAligned) {
        return ConsoleStyle.pad(text, targetWidth, rightAligned);
    }

    public String rule(int width) {
        return style.rule(width);
    }

    public String rule(int width, String label) {
        return rule(width) + ConsoleStyle.CELL_GAP
                + style.apply(label, ConsoleStyle.SEPARATOR);
    }

    public void heading(String title, PrintStream out) {
        style.heading(title, out);
    }

    public String loadBar(double ratio, AnsiFormat color) {
        return style.loadBar(ratio, color);
    }

    public String histogramBar(double ratio, int width, AnsiFormat color) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, ratio)) * width);

        if (ratio > 0 && filled == 0) {
            filled = 1;
        }

        return style.apply("█".repeat(filled), color)
                + " ".repeat(width - filled);
    }

    public int[] columnWidths(List<String> headers, List<List<String>> rows) {
        return IntStream.range(0, headers.size())
                .map(index -> Math.max(width(headers.get(index)),
                        rows.stream().mapToInt(row -> width(row.get(index))).max().orElse(0)))
                .toArray();
    }

    public String row(List<String> cells, int[] widths, int textColumns) {
        return IntStream.range(0, cells.size())
                .mapToObj(index -> pad(cells.get(index), widths[index], index >= textColumns))
                .collect(Collectors.joining(ConsoleStyle.CELL_GAP));
    }

    public List<String> align(List<String> headers, List<List<String>> rows, int textColumns) {
        int[] widths = columnWidths(headers, rows);
        List<String> lines = new ArrayList<>();
        lines.add(row(headers, widths, textColumns));
        rows.forEach(cells -> lines.add(row(cells, widths, textColumns)));
        return lines;
    }

    public List<String> table(List<String> headers, List<List<String>> rows, int textColumns) {
        List<String> aligned = align(headers, rows, textColumns);
        String separator = rule(width(aligned.get(0)));

        List<String> lines = new ArrayList<>();
        lines.add(style.apply(aligned.get(0), ConsoleStyle.TABLE_HEADER));
        lines.add(separator);
        lines.addAll(aligned.subList(1, aligned.size()));
        lines.add(separator);

        return lines;
    }

    public void printTable(List<String> headers, List<List<String>> rows, int textColumns, PrintStream out) {
        table(headers, rows, textColumns).forEach(out::println);
    }

    public List<String> keyValues(String title, List<List<String>> rows) {
        int[] widths = columnWidths(List.of("", ""), rows);
        int totalWidth = Math.max(width(title), widths[0] + widths[1] + ConsoleStyle.CELL_GAP.length());
        widths[0] = totalWidth - widths[1] - ConsoleStyle.CELL_GAP.length();

        List<String> lines = new ArrayList<>(List.of(
                style.apply(title, ConsoleStyle.HEADING), rule(totalWidth)));

        rows.forEach(cells -> lines.add(row(cells, widths, 1)));

        return lines;
    }

    public void columns(List<String> left, List<String> right, PrintStream out) {
        columns(List.of(left, right), out);
    }

    public void columns(List<List<String>> columns, PrintStream out) {
        int[] widths = columns.stream().mapToInt(this::blockWidth).toArray();
        int height = columns.stream().mapToInt(List::size).max().orElse(0);
        String separator = style.apply(ConsoleStyle.COLUMN_SEPARATOR, ConsoleStyle.SEPARATOR);

        for (int row = 0; row < height; row++) {
            StringBuilder line = new StringBuilder();

            for (int column = 0; column < columns.size(); column++) {
                if (column > 0) {
                    line.append(separator);
                }

                List<String> lines = columns.get(column);
                String text = row < lines.size() ? lines.get(row) : "";
                line.append(pad(text, widths[column], false));
            }

            out.println(line.toString().stripTrailing());
        }
    }

    private int blockWidth(List<String> lines) {
        return lines.stream().mapToInt(this::width).max().orElse(0);
    }
}