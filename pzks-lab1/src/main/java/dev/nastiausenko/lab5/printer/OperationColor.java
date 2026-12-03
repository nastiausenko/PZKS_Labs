package dev.nastiausenko.lab5.printer;

import dev.nastiausenko.lab5.model.OperationType;
import hu.webarticum.treeprinter.text.AnsiFormat;

enum OperationColor {
    BLUE(AnsiFormat.BRIGHT_BLUE, AnsiFormat.BG_BRIGHT_BLUE, AnsiFormat.BG_BLUE),
    YELLOW(AnsiFormat.BRIGHT_YELLOW, AnsiFormat.BG_BRIGHT_YELLOW, AnsiFormat.BG_YELLOW),
    GREEN(AnsiFormat.BRIGHT_GREEN, AnsiFormat.BG_BRIGHT_GREEN, AnsiFormat.BG_GREEN),
    MAGENTA(AnsiFormat.BRIGHT_MAGENTA, AnsiFormat.BG_BRIGHT_MAGENTA, AnsiFormat.BG_MAGENTA);

    private final AnsiFormat foreground;
    private final AnsiFormat background;
    private final AnsiFormat darkerBackground;

    OperationColor(AnsiFormat foreground, AnsiFormat background, AnsiFormat darkerBackground) {
        this.foreground = foreground;
        this.background = background;
        this.darkerBackground = darkerBackground;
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

    AnsiFormat background(boolean darker) {
        return darker ? darkerBackground : background;
    }
}
