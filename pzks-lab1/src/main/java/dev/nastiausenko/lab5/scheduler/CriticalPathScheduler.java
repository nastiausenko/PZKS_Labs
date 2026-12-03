package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CriticalPathScheduler implements OperationScheduler {
    @Override
    public SimulationResult schedule(OperationGraph graph, SystemConfig config) {
        Map<Integer, Long> paths = remainingPaths(graph.operations(), config);
        Comparator<Operation> priority = Comparator
                .comparingLong((Operation operation) -> paths.get(operation.id())).reversed()
                .thenComparingInt(Operation::id);
        return ListScheduler.schedule(graph, config, priority);
    }

    private Map<Integer, Long> remainingPaths(List<Operation> operations, SystemConfig config) {
        Map<Integer, Long> paths = new HashMap<>();
        for (int i = operations.size() - 1; i >= 0; i--) {
            Operation operation = operations.get(i);
            long length = config.getDuration(operation.type()) + paths.getOrDefault(operation.id(), 0L);
            paths.put(operation.id(), length);
            for (int dependency : operation.dependencies()) {
                paths.merge(dependency, length, Math::max);
            }
        }
        return paths;
    }
}
