package dev.nastiausenko.lab5.model;

import java.util.List;

public record SimulationResult(List<ScheduledOperation> scheduledOperations, long totalTime) {
    public SimulationResult {
        scheduledOperations = List.copyOf(scheduledOperations);
    }
}
