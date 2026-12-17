package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.util.Comparator;

public final class BasicOperationScheduler implements OperationScheduler {
    @Override
    public SimulationResult schedule(OperationGraph graph, SystemConfig config) {
        return ListScheduler.schedule(graph, config, Comparator.comparingInt(Operation::id));
    }
}
