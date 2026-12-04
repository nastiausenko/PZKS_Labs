package dev.nastiausenko.lab5.simulation;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

public final class SimulationState {
    private final List<OperationUnit> units;
    private final boolean instantFunctions;

    private final Map<Integer, Operation> operationsById = new LinkedHashMap<>();
    private final Map<Integer, ScheduledOperation> executionsById = new LinkedHashMap<>();
    private final Map<OperationUnit, ScheduledOperation> activeExecutions = new HashMap<>();

    private long currentTime;

    public SimulationState(OperationGraph graph, SystemConfig config) {
        units = List.copyOf(config.createUnits());
        instantFunctions = config.getDuration(OperationType.FUNCTION) == 0;

        for (Operation operation : graph.operations()) {
            operationsById.put(operation.id(), operation);
        }
    }

    public long currentTime() {
        return currentTime;
    }

    public List<OperationUnit> units() {
        return units;
    }

    public List<ScheduledOperation> scheduledOperations() {
        return List.copyOf(executionsById.values());
    }

    public OperationStatus statusOf(int operationId) {
        return statusOf(getOperation(operationId));
    }

    public List<Operation> readyOperations() {
        return operationsById.values().stream()
                .filter(operation -> statusOf(operation) == OperationStatus.READY)
                .toList();
    }

    public void completeInstantFunctions() {
        if (!instantFunctions) {
            return;
        }

        for (Operation operation : operationsById.values()) {
            if (operation.type() == OperationType.FUNCTION && statusOf(operation) == OperationStatus.READY) {
                ScheduledOperation execution = new ScheduledOperation(operation, null, currentTime, currentTime);
                executionsById.put(operation.id(), execution);
            }
        }
    }

    public boolean hasUnscheduledOperations() {
        return executionsById.size() < operationsById.size();
    }

    public boolean isUnitFree(OperationUnit unit) {
        validateUnit(unit);
        return !activeExecutions.containsKey(unit);
    }

    public ScheduledOperation startOperation(int operationId, OperationUnit unit) {
        Operation operation = getOperation(operationId);
        validateOperationStart(operation, unit);

        long endTime = Math.addExact(currentTime, unit.duration());
        ScheduledOperation execution = new ScheduledOperation(operation, unit, currentTime, endTime);

        executionsById.put(operationId, execution);

        if (endTime > currentTime) {
            activeExecutions.put(unit, execution);
        }

        return execution;
    }

    private void validateOperationStart(Operation operation, OperationUnit unit) {
        if (!isUnitFree(unit)) {
            throw new IllegalStateException("Блок " + unit.getName() + " зайнятий");
        }

        if (unit.type() != operation.type()) {
            throw new IllegalArgumentException("Блок " + unit.getName() + " не підтримує операцію "
                    + operation.type().getSymbol());
        }

        if (statusOf(operation) != OperationStatus.READY) {
            throw new IllegalStateException("Операція " + Operation.label(operation.id()) + " не готова до запуску");
        }
    }

    private void validateUnit(OperationUnit unit) {
        if (unit == null || !units.contains(unit)) {
            throw new IllegalArgumentException("Блок не належить до конфігурації системи");
        }
    }

    public OptionalLong nextCompletionTime() {
        return activeExecutions.values().stream().mapToLong(ScheduledOperation::endTime).min();
    }

    public void advanceTo(long time) {
        if (time < currentTime) {
            throw new IllegalArgumentException("Модельний час не може рухатися назад");
        }

        currentTime = time;
        activeExecutions.values().removeIf(execution -> execution.endTime() <= currentTime);
    }

    private OperationStatus statusOf(Operation operation) {
        ScheduledOperation execution = executionsById.get(operation.id());

        if (execution != null) {
            return isCompleted(execution) ? OperationStatus.COMPLETED : OperationStatus.RUNNING;
        }

        boolean dependenciesCompleted = operation.dependencies().stream().allMatch(this::isCompleted);
        return dependenciesCompleted ? OperationStatus.READY : OperationStatus.WAITING;
    }

    private boolean isCompleted(int operationId) {
        ScheduledOperation execution = executionsById.get(operationId);
        return execution != null && isCompleted(execution);
    }

    private boolean isCompleted(ScheduledOperation execution) {
        return execution.endTime() <= currentTime;
    }

    private Operation getOperation(int operationId) {
        Operation operation = operationsById.get(operationId);

        if (operation == null) {
            throw new IllegalArgumentException("Невідома операція " + Operation.label(operationId));
        }

        return operation;
    }
}