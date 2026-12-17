package dev.nastiausenko.expression;

import dev.nastiausenko.lab4.DistributiveTransformer;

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
    private static final AnsiFormat BEFORE_COLOR = AnsiFormat.BOLD.compose(AnsiFormat.BRIGHT_YELLOW);
    private static final AnsiFormat AFTER_COLOR = AnsiFormat.BOLD.compose(AnsiFormat.BRIGHT_GREEN);
    private static final AnsiFormat SEPARATOR_COLOR = AnsiFormat.BRIGHT_BLACK;
    private static final String COLUMN_SEPARATOR = "   │   ";

    public void printTransformationLegend() {
        System.out.println("Кольори перетворення: " + color("було", BEFORE_COLOR)
                + " → " + color("стало", AFTER_COLOR) + ".");
    }

    public void printDistributiveForm(String title, DistributiveTransformer.Form form,
                                      List<DistributiveTransformer.Form> forms) {
        if (form.parentIndex() < 0) {
            System.out.println(title + ": " + form.root().toInfixString());
            return;
        }

        ExpressionNode before = forms.get(form.parentIndex()).root();
        ExpressionNode after = form.root();

        for (int child : form.path()) {
            before = before.getChildren().get(child);
            after = after.getChildren().get(child);
        }

        ExpressionNode changed = after;
        String expression = form.root().toInfixString((node, text) ->
                node == changed ? color(text, AFTER_COLOR) : text);

        System.out.println(title + ": " + expression);
        System.out.println("  " + color("Отримано з форми " + (form.parentIndex() + 1), TITLE_COLOR)
                + ": " + form.rule());
        System.out.println("  Перетворення: " + color(before.toInfixString(), BEFORE_COLOR)
                + " → " + color(after.toInfixString(), AFTER_COLOR));
    }

    public void printSideBySide(List<String> titles, List<ExpressionNode> roots) {
        validateInput(titles, roots);

        List<List<String>> columns = new ArrayList<>();
        for (int i = 0; i < roots.size(); i++) {
            List<String> column = new ArrayList<>();
            column.add(color(titles.get(i), TITLE_COLOR));
            column.add("");
            column.addAll(render(roots.get(i)));
            columns.add(column);
        }

        printColumns(columns);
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
