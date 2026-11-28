package dev.nastiausenko.expression;

import dev.nastiausenko.lab3.CommutativeTransformer;

import hu.webarticum.treeprinter.AnsiMode;
import hu.webarticum.treeprinter.SimpleTreeNode;
import hu.webarticum.treeprinter.printer.traditional.TraditionalTreePrinter;
import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;
import hu.webarticum.treeprinter.text.TextUtil;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

public class ExpressionTreePrinter {

    private static final AnsiFormat TITLE_COLOR = AnsiFormat.BOLD.compose(AnsiFormat.BRIGHT_BLUE);
    private static final AnsiFormat TERM_COLOR = AnsiFormat.BOLD.compose(AnsiFormat.BRIGHT_CYAN);
    private static final AnsiFormat SEPARATOR_COLOR = AnsiFormat.BRIGHT_BLACK;
    private static final String COLUMN_SEPARATOR = "   │   ";

    public void printLegend() {
        System.out.println("Кольори: "
                        + color("операції", AnsiFormat.YELLOW) + ", "
                        + color("змінні", AnsiFormat.CYAN) + ", "
                        + color("числа й константи", AnsiFormat.GREEN) + ", "
                        + color("функції", AnsiFormat.MAGENTA) + "."
        );
    }

    public void printTermGroups(List<CommutativeTransformer.TermGroup> groups, ExpressionNode input) {
        printColumns(List.of(buildTermColumn(groups, input, false), buildTermColumn(groups, input, true)));
    }

    private List<String> buildTermColumn(List<CommutativeTransformer.TermGroup> groups, ExpressionNode input, boolean sorted) {
        String title = sorted ? "Сортування за спаданням ваги:" : "Виділення термів і визначення ваг:";
        List<String> column = new ArrayList<>();
        column.add(color(title, TITLE_COLOR));
        column.add("");

        if (groups.isEmpty()) {
            column.add(formatTerm(1, input.toInfixString(), input.getOperationCount()));
            return column;
        }

        for (int i = 0; i < groups.size(); i++) {
            CommutativeTransformer.TermGroup group = groups.get(i);
            column.add(color("  Група " + (i + 1), TITLE_COLOR));
            column.add(sorted ? "" : color("    Вираз: " + group.expression(), SEPARATOR_COLOR));

            List<CommutativeTransformer.Term> terms = sorted ? group.sortedTerms() : group.terms();
            for (CommutativeTransformer.Term term : terms) {
                int termNumber = group.terms().indexOf(term) + 1;
                column.add(formatTerm(termNumber, term.expression(), term.weight()));
            }

            column.add("");
        }

        return column;
    }

    private String formatTerm(int termNumber, String expression, int weight) {
        String label = "⟦ T" + termNumber + ": " + expression + " ⟧";
        String weightLabel = "вага: " + weight;

        return "    " + color(label, TERM_COLOR) + "  " + color(weightLabel, AnsiFormat.YELLOW);
    }

    public void printSideBySide(List<String> titles, List<ExpressionNode> roots) {
        printSideBySide(titles, roots, true);
    }

    public void printSideBySide(List<String> titles, List<ExpressionNode> roots, boolean includeStatistics) {
        validateInput(titles, roots);

        List<List<String>> drawings = roots.stream()
                .map(this::render)
                .toList();

        int drawingHeight = maxHeight(drawings);

        List<List<String>> columns = new ArrayList<>();

        for (int i = 0; i < roots.size(); i++) {
            columns.add(buildColumn(
                    titles.get(i),
                    roots.get(i),
                    drawings.get(i),
                    drawingHeight,
                    includeStatistics
            ));
        }

        printColumns(columns);
    }

    private List<String> buildColumn(
            String title,
            ExpressionNode root,
            List<String> drawing,
            int drawingHeight,
            boolean includeStatistics
    ) {
        List<String> column = new ArrayList<>();

        column.add(color(title, TITLE_COLOR));
        column.add("");
        column.addAll(drawing);

        padColumn(column, drawingHeight + 2);

        if (includeStatistics) {
            column.add("");
            column.addAll(buildStatistics(root));
        }

        return column;
    }

    private void padColumn(List<String> column, int height) {
        while (column.size() < height) {
            column.add("");
        }
    }

    private List<String> buildStatistics(ExpressionNode root) {
        List<String> statistics = new ArrayList<>();
        List<List<ExpressionNode>> levels = root.getLevels();

        int maxWidth = levels.stream()
                .mapToInt(List::size)
                .max()
                .orElse(0);

        statistics.add("Операцій: " + root.getOperationCount());
        statistics.add("Ярусів: " + root.getHeight());
        statistics.add("Макс. ширина: " + maxWidth);
        statistics.add("Дисбаланс ваг: " + root.getWeightImbalance());

        for (int i = 0; i < levels.size(); i++) {
            statistics.add(formatLevel(i + 1, levels.get(i)));
        }

        return statistics;
    }

    private String formatLevel(int number, List<ExpressionNode> operations) {
        List<String> labels = operations.stream()
                .map(this::formatNode)
                .toList();

        return "Ярус " + number + ": " + String.join(" ", labels);
    }

    private void printColumns(List<List<String>> columns) {
        int height = maxHeight(columns);

        int[] widths = columns.stream()
                .mapToInt(this::columnWidth)
                .toArray();

        System.out.println();

        for (int row = 0; row < height; row++) {
            System.out.println(formatRow(columns, widths, row).stripTrailing());
        }
    }

    private String formatRow(List<List<String>> columns, int[] widths, int row) {
        StringBuilder line = new StringBuilder();

        for (int i = 0; i < columns.size(); i++) {
            String text = getLine(columns.get(i), row);

            line.append(text);

            if (i < columns.size() - 1) {
                int padding = widths[i] - visibleWidth(text);

                line.append(" ".repeat(padding)).append(color(COLUMN_SEPARATOR, SEPARATOR_COLOR));
            }
        }

        return line.toString();
    }

    private String getLine(List<String> column, int row) {
        return row < column.size() ? column.get(row) : "";
    }

    private int maxHeight(List<List<String>> columns) {
        return columns.stream()
                .mapToInt(List::size)
                .max()
                .orElse(0);
    }

    private int columnWidth(List<String> column) {
        return column.stream()
                .mapToInt(this::visibleWidth)
                .max()
                .orElse(0);
    }

    private List<String> render(ExpressionNode root) {
        TraditionalTreePrinter printer = new TraditionalTreePrinter(AnsiMode.ENABLED, SEPARATOR_COLOR);
        String drawing = printer.stringify(toLibraryNode(root));

        return normalize(drawing).lines().toList();
    }

    private SimpleTreeNode toLibraryNode(ExpressionNode root) {
        SimpleTreeNode node = new SimpleTreeNode(ConsoleText.of(nodeLabel(root)).format(nodeColor(root)));

        for (ExpressionNode child : root.getChildren()) {
            node.addChild(toLibraryNode(child));
        }

        return node;
    }

    private String nodeLabel(ExpressionNode node) {
        return node.isUnaryMinus() ? "−" : node.getValue();
    }

    private String formatNode(ExpressionNode node) {
        return color(nodeLabel(node), nodeColor(node));
    }

    private AnsiFormat nodeColor(ExpressionNode node) {
        return switch (node.getType()) {
            case NUMBER, CONSTANT -> AnsiFormat.GREEN;
            case IDENTIFIER -> AnsiFormat.CYAN;
            case FUNCTION -> AnsiFormat.MAGENTA;
            default -> AnsiFormat.YELLOW;
        };
    }

    private String color(String text, AnsiFormat format) {
        return normalize(ConsoleText.of(text).format(format).ansi());
    }

    private int visibleWidth(String text) {
        String plain = normalize(TextUtil.ansiToPlain(text));

        return plain.codePointCount(0, plain.length());
    }

    private String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC);
    }


    private void validateInput(List<String> titles, List<ExpressionNode> roots) {
        if (roots.isEmpty() || titles.size() != roots.size()) {
            throw new IllegalArgumentException();
        }
    }
}
