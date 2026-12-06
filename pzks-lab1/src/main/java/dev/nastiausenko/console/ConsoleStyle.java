package dev.nastiausenko.console;

import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;
import hu.webarticum.treeprinter.text.TextUtil;

import java.io.PrintStream;
import java.text.Normalizer;

public final class ConsoleStyle {
    public static final int MAX_LINE_WIDTH = 160;
    public static final int BAR_WIDTH = 10;
    public static final String CELL_GAP = "   ";
    public static final String COLUMN_SEPARATOR = "   │   ";

    public static final AnsiFormat HEADING = AnsiFormat.BOLD;
    public static final AnsiFormat TABLE_HEADER = AnsiFormat.BOLD;
    public static final AnsiFormat SEPARATOR = AnsiFormat.BRIGHT_BLACK;
    public static final AnsiFormat SUCCESS = AnsiFormat.BRIGHT_GREEN;
    public static final AnsiFormat BEST = AnsiFormat.BOLD.compose(SUCCESS);
    public static final AnsiFormat WARNING = AnsiFormat.BRIGHT_YELLOW;
    public static final AnsiFormat ERROR = AnsiFormat.BRIGHT_RED;
    public static final AnsiFormat BEFORE = AnsiFormat.BOLD.compose(WARNING);
    public static final AnsiFormat AFTER = BEST;
    public static final AnsiFormat OPERAND = AnsiFormat.CYAN;
    public static final AnsiFormat LITERAL = AnsiFormat.GREEN;
    public static final AnsiFormat BAR_TEXT = AnsiFormat.BLACK;
    public static final AnsiFormat TOTAL_BAR = AnsiFormat.WHITE;

    private final boolean useColor;

    public ConsoleStyle() {
        this(colorsEnabledByDefault());
    }

    public ConsoleStyle(boolean useColor) {
        this.useColor = useColor;
    }

    public static boolean colorsEnabledByDefault() {
        return System.getenv().getOrDefault("NO_COLOR", "").isEmpty();
    }

    public boolean useColor() {
        return useColor;
    }

    public String apply(String text, AnsiFormat format) {
        if (!useColor) {
            return normalize(TextUtil.ansiToPlain(text));
        }
        String formatted = format != AnsiFormat.NONE && !text.isEmpty()
                ? ConsoleText.ofAnsi(text).format(format).ansi() : text;
        return normalize(formatted);
    }

    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC);
    }

    public static int width(String text) {
        String plain = normalize(TextUtil.ansiToPlain(text));
        return plain.codePointCount(0, plain.length());
    }

    public static String pad(String text, int targetWidth, boolean rightAligned) {
        String spaces = " ".repeat(Math.max(0, targetWidth - width(text)));
        return rightAligned ? spaces + text : text + spaces;
    }

    public static String center(String text, int targetWidth) {
        return center(text, targetWidth, " ");
    }

    public static String center(String text, int targetWidth, String fill) {
        int available = Math.max(0, targetWidth - width(text));
        int leading = available / 2;
        return fill.repeat(leading) + text + fill.repeat(available - leading);
    }

    public String rule(int width) {
        return apply("─".repeat(width), SEPARATOR);
    }

    public void heading(String title, PrintStream out) {
        out.println("\n" + apply(title, HEADING));
    }

    public String loadBar(double ratio, AnsiFormat color) {
        return loadBar(ratio, color, AnsiFormat.NONE);
    }

    public String loadBar(double ratio, AnsiFormat color, AnsiFormat emphasis) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, ratio)) * BAR_WIDTH);
        return apply("█".repeat(filled), color.compose(emphasis))
                + apply("░".repeat(BAR_WIDTH - filled), SEPARATOR.compose(emphasis));
    }
}
