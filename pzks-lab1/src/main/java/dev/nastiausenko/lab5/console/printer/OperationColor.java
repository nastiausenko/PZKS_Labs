package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.lab5.graph.OperationType;
import hu.webarticum.treeprinter.text.AnsiFormat;

enum OperationColor {
    BLUE(AnsiFormat.BRIGHT_BLUE, AnsiFormat.BG_BRIGHT_BLUE),
    YELLOW(AnsiFormat.BRIGHT_YELLOW, AnsiFormat.BG_BRIGHT_YELLOW),
    GREEN(AnsiFormat.BRIGHT_GREEN, AnsiFormat.BG_BRIGHT_GREEN),
    MAGENTA(AnsiFormat.BRIGHT_MAGENTA, AnsiFormat.BG_BRIGHT_MAGENTA);

    private final AnsiFormat foreground;
    private final AnsiFormat background;
    OperationColor(AnsiFormat foreground, AnsiFormat background) {
        this.foreground = foreground;
        this.background = background;
    }

    static OperationColor forType(OperationType type) {
        return switch (type) {
            case ADDITION -> BLUE;
            case SUBTRACTION -> YELLOW;
            case MULTIPLICATION -> GREEN;
            case DIVISION -> MAGENTA;
        };
    }

    AnsiFormat foreground() {
        return foreground;
    }

    AnsiFormat background() {
        return background;
    }
}
