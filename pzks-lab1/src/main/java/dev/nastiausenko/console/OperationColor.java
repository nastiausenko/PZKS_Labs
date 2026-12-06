package dev.nastiausenko.console;

import hu.webarticum.treeprinter.text.AnsiFormat;

public enum OperationColor {
    ADDITION(AnsiFormat.BRIGHT_BLUE, AnsiFormat.BG_BRIGHT_BLUE, "dbeafe"),
    SUBTRACTION(AnsiFormat.BRIGHT_YELLOW, AnsiFormat.BG_BRIGHT_YELLOW, "ffedd5"),
    MULTIPLICATION(AnsiFormat.BRIGHT_GREEN, AnsiFormat.BG_BRIGHT_GREEN, "dcfce7"),
    DIVISION(AnsiFormat.BRIGHT_MAGENTA, AnsiFormat.BG_BRIGHT_MAGENTA, "ede9fe"),
    FUNCTION(AnsiFormat.BRIGHT_CYAN, AnsiFormat.BG_BRIGHT_CYAN, "cffafe");

    private final AnsiFormat foreground;
    private final AnsiFormat background;
    private final String graphFill;

    OperationColor(AnsiFormat foreground, AnsiFormat background, String graphFill) {
        this.foreground = foreground;
        this.background = background;
        this.graphFill = graphFill;
    }

    public static OperationColor forSymbol(String symbol) {
        return switch (symbol) {
            case "+" -> ADDITION;
            case "-", "−" -> SUBTRACTION;
            case "*" -> MULTIPLICATION;
            case "/" -> DIVISION;
            default -> FUNCTION;
        };
    }

    public AnsiFormat foreground() {
        return foreground;
    }

    public AnsiFormat background() {
        return background;
    }

    public String graphFill() {
        return graphFill;
    }
}
