package dev.nastiausenko.lab5.simulation;

import dev.nastiausenko.lab5.graph.OperationType;

public record OperationUnit(OperationType type, int number, int duration) {
    public OperationUnit {
        if (type == null) {
            throw new IllegalArgumentException("Тип операційного блока не задано");
        }
        if (number < 1) {
            throw new IllegalArgumentException("Номер операційного блока має бути додатним");
        }
        if (duration < type.minimumDuration()) {
            throw new IllegalArgumentException("Недопустима тривалість операції " + type.getSymbol());
        }
    }

    public String getName() {
        return type.getUnitPrefix() + number;
    }
}
