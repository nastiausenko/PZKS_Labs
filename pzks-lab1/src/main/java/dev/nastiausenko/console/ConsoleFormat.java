package dev.nastiausenko.console;

import java.util.OptionalDouble;

public final class ConsoleFormat {
    public static final String UNDEFINED = "—";
    public static final String SPEEDUP_FORMAT = "%.2f×";
    public static final String PERCENT_FORMAT = "%.2f %%";

    private ConsoleFormat() { }

    public static String speedup(OptionalDouble value) {
        return value.isPresent() ? SPEEDUP_FORMAT.formatted(value.getAsDouble()) : UNDEFINED;
    }

    public static String percent(OptionalDouble value) {
        return value.isPresent() ? percent(value.getAsDouble()) : UNDEFINED;
    }

    public static String percent(double value) {
        return PERCENT_FORMAT.formatted(value * 100);
    }

    public static String ticks(long value) {
        return quantity(value, "такт", "такти", "тактів");
    }

    public static String quantity(long value, String one, String few, String many) {
        long ending = value % 100;
        String suffix = ending >= 11 && ending <= 14 ? many : switch ((int) (value % 10)) {
            case 1 -> one;
            case 2, 3, 4 -> few;
            default -> many;
        };
        return value + " " + suffix;
    }
}
