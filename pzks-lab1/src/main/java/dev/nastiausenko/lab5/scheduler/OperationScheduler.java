package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.model.OperationGraph;
import dev.nastiausenko.lab5.model.SimulationResult;
import dev.nastiausenko.lab5.model.SystemConfig;

public interface OperationScheduler {
    SimulationResult schedule(OperationGraph graph, SystemConfig config);
}
