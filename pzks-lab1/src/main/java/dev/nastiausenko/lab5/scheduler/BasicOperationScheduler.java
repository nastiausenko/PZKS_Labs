package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.model.Operation;
import dev.nastiausenko.lab5.model.OperationGraph;
import dev.nastiausenko.lab5.model.SimulationResult;
import dev.nastiausenko.lab5.model.SystemConfig;

import java.util.Comparator;

public final class BasicOperationScheduler implements OperationScheduler {
    @Override
    public SimulationResult schedule(OperationGraph graph, SystemConfig config) {
        return ListScheduler.schedule(graph, config, Comparator.comparingInt(Operation::id));
    }
}
