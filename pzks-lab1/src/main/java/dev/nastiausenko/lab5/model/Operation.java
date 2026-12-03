package dev.nastiausenko.lab5.model;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public record Operation(int id, OperationType type, Operand left, Operand right) {
    public Operation {
        if (id < 1) {
            throw new IllegalArgumentException("Ідентифікатор операції має бути додатним");
        }
        Objects.requireNonNull(type, "Тип операції не задано");
        Objects.requireNonNull(left, "Лівий операнд не задано");
        Objects.requireNonNull(right, "Правий операнд не задано");
    }

    public List<Integer> dependencies() {
        return Stream.of(left, right)
                .filter(operand -> operand instanceof Operand.Result)
                .map(operand -> ((Operand.Result) operand).operationId())
                .distinct()
                .toList();
    }

    public String expression() {
        return left.text() + " " + type.getSymbol() + " " + right.text();
    }

    public static String label(int id) {
        return "О" + id;
    }
}
