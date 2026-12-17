package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.config.SystemConfig;

public interface OperationScheduler {
    SimulationResult schedule(OperationGraph graph, SystemConfig config);
}
