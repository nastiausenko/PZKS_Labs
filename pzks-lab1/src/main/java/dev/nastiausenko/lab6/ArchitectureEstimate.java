package dev.nastiausenko.lab6;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Architecture-dependent priority, not a proof about descendants of a graph. */
public record ArchitectureEstimate(long lowerBound, long estimatedTime, long sequentialTime,
                                   int operations, boolean schedulable) {
    public static ArchitectureEstimate calculate(OperationGraph graph, SystemConfig config) {
        Map<Integer, Long> finishes = new HashMap<>();
        Map<OperationType, Integer> counts = new EnumMap<>(OperationType.class);
        Map<OperationType, TreeMap<Long, Integer>> demand = new EnumMap<>(OperationType.class);

        // ASAP times assume unlimited resources and expose simultaneous demand.
        for (Operation operation : graph.operations()) {
            long start = operation.dependencies().stream().mapToLong(finishes::get).max().orElse(0);
            int duration = config.getDuration(operation.type());
            finishes.put(operation.id(), start + duration);
            if (duration == 0) {
                continue;
            }
            counts.merge(operation.type(), 1, Integer::sum);
            TreeMap<Long, Integer> events = demand.computeIfAbsent(operation.type(), type -> new TreeMap<>());
            events.merge(start, 1, Integer::sum);
            events.merge(start + duration, -1, Integer::sum);
        }

        long work = PerformanceMetrics.sequentialTime(graph, config);
        long bound = PerformanceMetrics.criticalPathTime(graph, config);
        long contention = 0;

        for (var entry : counts.entrySet()) {
            OperationType type = entry.getKey();
            int units = config.getUnitCount(type);
            if (units == 0) {
                return new ArchitectureEstimate(Long.MAX_VALUE, Long.MAX_VALUE,
                        work, graph.operations().size(), false);
            }
            long batches = divideUp(entry.getValue(), units);
            bound = Math.max(bound, batches * config.getDuration(type));

            long excessWork = 0;
            long previousTime = 0;
            int active = 0;
            for (var event : demand.get(type).entrySet()) {
                excessWork += Math.max(0, active - units) * (event.getKey() - previousTime);
                active += event.getValue();
                previousTime = event.getKey();
            }
            contention = Math.max(contention, divideUp(excessWork, units));
        }

        // Only bound is a lower bound. Adding contention is a ranking heuristic.
        return new ArchitectureEstimate(bound, bound + contention, work, graph.operations().size(), true);
    }

    private static long divideUp(long value, int divisor) {
        return value / divisor + (value % divisor == 0 ? 0 : 1);
    }
}
