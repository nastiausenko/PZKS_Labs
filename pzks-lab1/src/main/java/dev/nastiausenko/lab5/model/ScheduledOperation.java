package dev.nastiausenko.lab5.model;

public record ScheduledOperation(Operation operation, OperationUnit unit, long startTime, long endTime) {
}
