package dev.nastiausenko.lab5.graph;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public record Operation(int id, OperationType type, String functionName, List<Operand> operands) {
    public Operation(int id, OperationType type, Operand left, Operand right) {
        this(id, type, null, List.of(left, right));
    }

    public Operation {
        if (id < 1) {
            throw new IllegalArgumentException("Ідентифікатор операції має бути додатним");
        }
        Objects.requireNonNull(type, "Тип операції не задано");
        operands = List.copyOf(operands);
        if (type == OperationType.FUNCTION) {
            if (functionName == null || functionName.isBlank() || operands.isEmpty()) {
                throw new IllegalArgumentException("Для функції потрібно вказати назву й аргументи");
            }
        } else if (functionName != null || operands.size() != 2) {
            throw new IllegalArgumentException("Арифметична операція має містити два операнди");
        }
    }

    public Operand left() {
        return operands.get(0);
    }

    public Operand right() {
        return operands.get(1);
    }

    public List<Integer> dependencies() {
        return operands.stream()
                .filter(operand -> operand instanceof Operand.Result)
                .map(operand -> ((Operand.Result) operand).operationId())
                .distinct()
                .toList();
    }

    public String expression() {
        if (type == OperationType.FUNCTION) {
            String arguments = operands.stream().map(Operand::text).collect(Collectors.joining(", "));
            return functionName + "(" + arguments + ")";
        }
        return left().text() + " " + type.getSymbol() + " " + right().text();
    }

    public static String label(int id) {
        return "О" + id;
    }
}
