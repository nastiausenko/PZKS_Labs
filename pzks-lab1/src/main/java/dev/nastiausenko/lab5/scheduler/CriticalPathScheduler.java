package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.SimulationResult;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CriticalPathScheduler implements OperationScheduler {
    @Override
    public SimulationResult schedule(OperationGraph graph, SystemConfig config) {
        Map<Integer, Long> pathLengths = calculateRemainingPathLengths(graph.operations(), config);

        Comparator<Operation> priority = Comparator
                .comparingLong((Operation operation) -> pathLengths.get(operation.id()))
                .reversed()
                .thenComparingInt(Operation::id);

        return ListScheduler.schedule(graph, config, priority);
    }

    private Map<Integer, Long> calculateRemainingPathLengths(List<Operation> operations, SystemConfig config) {
        Map<Integer, Long> pathLengths = new HashMap<>();

        for (int i = operations.size() - 1; i >= 0; i--) {
            Operation operation = operations.get(i);
            int id = operation.id();

            long duration = config.getDuration(operation.type());
            long remainingLength = pathLengths.getOrDefault(id, 0L);
            long pathLength = duration + remainingLength;

            pathLengths.put(id, pathLength);

            for (int dependencyId : operation.dependencies()) {
                pathLengths.merge(dependencyId, pathLength, Math::max);
            }
        }

        return pathLengths;
    }
}