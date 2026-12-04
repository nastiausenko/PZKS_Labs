package dev.nastiausenko.lab5.graph;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record OperationGraph(List<Operation> operations, Operand result) {
    public OperationGraph {
        operations = List.copyOf(operations);
        Objects.requireNonNull(result, "Результат графа не задано");

        validateGraph(operations, result);
    }

    private static void validateGraph(List<Operation> operations, Operand result) {
        Set<Integer> visitedIds = new HashSet<>();

        for (Operation operation : operations) {
            int id = operation.id();

            if (visitedIds.contains(id)) {
                throw new IllegalArgumentException("Повторний ідентифікатор операції: " + id);
            }

            if (!visitedIds.containsAll(operation.dependencies())) {
                throw new IllegalArgumentException("Залежності мають передувати операції " + Operation.label(id));
            }

            visitedIds.add(id);
        }

        if (result instanceof Operand.Result reference && !visitedIds.contains(reference.operationId())) {
            throw new IllegalArgumentException("Результат посилається на відсутню операцію");
        }
    }
}