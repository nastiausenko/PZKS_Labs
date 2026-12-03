package dev.nastiausenko.lab5.simulation;

import dev.nastiausenko.lab5.graph.Operation;

public record ScheduledOperation(Operation operation, OperationUnit unit, long startTime, long endTime) {
}
