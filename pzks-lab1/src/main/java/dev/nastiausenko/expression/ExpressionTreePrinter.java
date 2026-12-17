package dev.nastiausenko.expression;

import dev.nastiausenko.console.ConsoleLayout;
import dev.nastiausenko.console.ConsoleStyle;
import dev.nastiausenko.console.OperationColor;
import dev.nastiausenko.lab4.DistributiveTransformer;

import hu.webarticum.treeprinter.AnsiMode;
import hu.webarticum.treeprinter.SimpleTreeNode;
import hu.webarticum.treeprinter.printer.traditional.TraditionalTreePrinter;
import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

public class ExpressionTreePrinter {

    private final ConsoleStyle style = new ConsoleStyle();
    private final ConsoleLayout layout = new ConsoleLayout(style);

    public void print(String title, ExpressionNode root, PrintStream out) {
        style.heading(title, out);
        out.println();
        renderLines(root, style.useColor()).forEach(out::println);
    }

    public void printTransformationLegend() {
        System.out.println("Кольори перетворення: " + style.apply("було", ConsoleStyle.BEFORE)
                + " → " + style.apply("стало", ConsoleStyle.AFTER) + ".");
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
                node == changed ? style.apply(text, ConsoleStyle.AFTER) : text);

        System.out.println(title + ": " + expression);
        System.out.println("  " + style.apply("Отримано з форми " + (form.parentIndex() + 1), ConsoleStyle.HEADING)
                + ": " + form.rule());
        System.out.println("  Перетворення: " + style.apply(before.toInfixString(), ConsoleStyle.BEFORE)
                + " → " + style.apply(after.toInfixString(), ConsoleStyle.AFTER));
    }

    public void printSideBySide(List<String> titles, List<ExpressionNode> roots) {
        printSideBySide(titles, roots, System.out);
    }

    public void printSideBySide(List<String> titles, List<ExpressionNode> roots, PrintStream out) {
        validateInput(titles, roots);

        List<List<String>> columns = new ArrayList<>();

        for (int i = 0; i < roots.size(); i++) {
            List<String> column = new ArrayList<>();
            column.add(style.apply(titles.get(i), ConsoleStyle.HEADING));
            column.add("");
            column.addAll(renderLines(roots.get(i), style.useColor()));
            columns.add(column);
        }

        out.println();
        layout.columns(columns, out);
    }

    public List<String> renderLines(ExpressionNode root, boolean useColor) {
        TraditionalTreePrinter printer = new TraditionalTreePrinter(
                useColor ? AnsiMode.ENABLED : AnsiMode.DISABLED, ConsoleStyle.SEPARATOR);

        String drawing = printer.stringify(toLibraryNode(root));
        return ConsoleStyle.normalize(drawing).lines().toList();
    }

    private SimpleTreeNode toLibraryNode(ExpressionNode root) {
        SimpleTreeNode node = new SimpleTreeNode(
                ConsoleText.of(nodeLabel(root)).format(nodeColor(root)));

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
            case NUMBER, CONSTANT -> ConsoleStyle.LITERAL;
            case IDENTIFIER -> ConsoleStyle.OPERAND;
            default -> OperationColor.forSymbol(node.getValue()).foreground();
        };
    }

    private void validateInput(List<String> titles, List<ExpressionNode> roots) {
        if (roots.isEmpty() || titles.size() != roots.size()) {
            throw new IllegalArgumentException("Кількість заголовків має відповідати кількості дерев");
        }
    }
}