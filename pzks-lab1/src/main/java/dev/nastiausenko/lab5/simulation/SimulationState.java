package dev.nastiausenko.lab5.simulation;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

public final class SimulationState {
    private final List<OperationUnit> units;
    private final int functionDuration;
    private final Map<Integer, Operation> operations = new LinkedHashMap<>();
    private final Map<Integer, ScheduledOperation> executions = new LinkedHashMap<>();
    private final Map<OperationUnit, ScheduledOperation> activeByUnit = new HashMap<>();
    private long currentTime;

    public SimulationState(OperationGraph graph, SystemConfig config) {
        units = config.createUnits();
        functionDuration = config.getDuration(OperationType.FUNCTION);
        for (Operation operation : graph.operations()) {
            operations.put(operation.id(), operation);
        }
    }

    public long currentTime() {
        return currentTime;
    }

    public List<OperationUnit> units() {
        return units;
    }

    public List<ScheduledOperation> scheduledOperations() {
        return List.copyOf(executions.values());
    }

    public OperationStatus statusOf(int operationId) {
        return statusOf(operation(operationId));
    }

    public List<Operation> readyOperations() {
        return operations.values().stream()
                .filter(operation -> statusOf(operation) == OperationStatus.READY)
                .toList();
    }

    public void completeInstantFunctions() {
        if (functionDuration != 0) {
            return;
        }

        for (Operation operation : operations.values()) {
            if (operation.type() == OperationType.FUNCTION && statusOf(operation) == OperationStatus.READY) {
                executions.put(operation.id(), new ScheduledOperation(operation, null, currentTime, currentTime));
            }
        }
    }

    public boolean hasUnscheduledOperations() {
        return executions.size() < operations.size();
    }

    public boolean isUnitFree(OperationUnit unit) {
        if (unit == null || !units.contains(unit)) {
            throw new IllegalArgumentException("Блок не належить до конфігурації системи");
        }
        return !activeByUnit.containsKey(unit);
    }

    public ScheduledOperation startOperation(int operationId, OperationUnit unit) {
        Operation operation = operation(operationId);
        if (!isUnitFree(unit)) {
            throw new IllegalStateException("Блок " + unit.getName() + " зайнятий");
        }
        if (unit.type() != operation.type()) {
            throw new IllegalArgumentException("Блок " + unit.getName() + " не підтримує операцію "
                    + operation.type().getSymbol());
        }
        if (statusOf(operation) != OperationStatus.READY) {
            throw new IllegalStateException("Операція " + Operation.label(operationId) + " не готова до запуску");
        }

        long endTime = Math.addExact(currentTime, unit.duration());
        ScheduledOperation execution = new ScheduledOperation(operation, unit, currentTime, endTime);
        executions.put(operationId, execution);
        if (endTime > currentTime) {
            activeByUnit.put(unit, execution);
        }
        return execution;
    }

    public OptionalLong nextCompletionTime() {
        return activeByUnit.values().stream().mapToLong(ScheduledOperation::endTime).min();
    }

    public void advanceTo(long time) {
        if (time < currentTime) {
            throw new IllegalArgumentException("Модельний час не може рухатися назад");
        }
        currentTime = time;
        activeByUnit.values().removeIf(execution -> execution.endTime() <= currentTime);
    }

    private OperationStatus statusOf(Operation operation) {
        ScheduledOperation execution = executions.get(operation.id());
        if (execution != null) {
            return execution.endTime() <= currentTime ? OperationStatus.COMPLETED : OperationStatus.RUNNING;
        }
        boolean ready = operation.dependencies().stream().allMatch(this::isCompleted);
        return ready ? OperationStatus.READY : OperationStatus.WAITING;
    }

    private boolean isCompleted(int operationId) {
        ScheduledOperation execution = executions.get(operationId);
        return execution != null && execution.endTime() <= currentTime;
    }

    private Operation operation(int operationId) {
        Operation operation = operations.get(operationId);
        if (operation == null) {
            throw new IllegalArgumentException("Невідома операція " + Operation.label(operationId));
        }
        return operation;
    }
}
