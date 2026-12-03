package dev.nastiausenko.lab5.graph;

public enum OperationType {
    ADDITION("+", "ADD"),
    SUBTRACTION("-", "SUB"),
    MULTIPLICATION("*", "MUL"),
    DIVISION("/", "DIV"),
    FUNCTION("FUNC", "FUNC");

    private final String symbol;
    private final String unitPrefix;

    OperationType(String symbol, String unitPrefix) {
        this.symbol = symbol;
        this.unitPrefix = unitPrefix;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getUnitPrefix() {
        return unitPrefix;
    }

    public int minimumDuration() {
        return this == FUNCTION ? 0 : 1;
    }
}
