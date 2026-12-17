package dev.nastiausenko.lab5.graph;

public enum OperationType {
    ADDITION("+", "ADD", 1),
    SUBTRACTION("-", "SUB", 1),
    MULTIPLICATION("*", "MUL", 1),
    DIVISION("/", "DIV", 1),
    FUNCTION("FUNC", "FUNC", 0);

    private final String symbol;
    private final String unitPrefix;
    private final int minimumDuration;

    OperationType(String symbol, String unitPrefix, int minimumDuration) {
        this.symbol = symbol;
        this.unitPrefix = unitPrefix;
        this.minimumDuration = minimumDuration;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getUnitPrefix() {
        return unitPrefix;
    }

    public int minimumDuration() {
        return minimumDuration;
    }
}