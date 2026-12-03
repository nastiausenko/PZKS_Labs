package dev.nastiausenko.lab5.simulation;

import java.util.List;

public record SimulationResult(List<OperationUnit> units, List<ScheduledOperation> scheduledOperations, long totalTime) {
    public SimulationResult {
        units = List.copyOf(units);
        scheduledOperations = List.copyOf(scheduledOperations);
    }
}
