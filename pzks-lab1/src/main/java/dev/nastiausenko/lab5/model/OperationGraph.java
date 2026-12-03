package dev.nastiausenko.lab5.model;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record OperationGraph(List<Operation> operations, Operand result) {
    public OperationGraph {
        operations = List.copyOf(operations);
        Objects.requireNonNull(result, "Результат графа не задано");
        Set<Integer> completed = new HashSet<>();
        for (Operation operation : operations) {
            if (completed.contains(operation.id())) {
                throw new IllegalArgumentException("Повторний ідентифікатор операції: " + operation.id());
            }
            if (!completed.containsAll(operation.dependencies())) {
                throw new IllegalArgumentException("Залежності мають передувати операції t" + operation.id());
            }
            completed.add(operation.id());
        }
        if (result instanceof Operand.Result reference && !completed.contains(reference.operationId())) {
            throw new IllegalArgumentException("Результат посилається на відсутню операцію");
        }
    }
}
