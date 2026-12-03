package dev.nastiausenko.lab5.simulation;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.ToLongFunction;

public record PerformanceMetrics(long sequentialTime, long parallelTime, long criticalPathTime,
                                 List<UnitLoad> unitLoads) {
    public PerformanceMetrics {
        unitLoads = List.copyOf(unitLoads);
    }

    public static PerformanceMetrics calculate(OperationGraph graph, SimulationResult result) {
        Map<Integer, Long> durations = new HashMap<>();
        Map<OperationUnit, Long> busyTimes = new HashMap<>();
        long sequential = 0;
        for (ScheduledOperation execution : result.scheduledOperations()) {
            long duration = execution.endTime() - execution.startTime();
            sequential += duration;
            durations.put(execution.operation().id(), duration);
            if (execution.unit() != null) {
                busyTimes.merge(execution.unit(), duration, Long::sum);
            }
        }

        List<UnitLoad> loads = result.units().stream()
                .map(unit -> new UnitLoad(unit, busyTimes.getOrDefault(unit, 0L)))
                .toList();
        long criticalPath = criticalPathTime(graph, operation -> durations.get(operation.id()));
        return new PerformanceMetrics(sequential, result.totalTime(), criticalPath, loads);
    }

    public static long criticalPathTime(OperationGraph graph, SystemConfig config) {
        return criticalPathTime(graph, operation -> config.getDuration(operation.type()));
    }

    public static long sequentialTime(OperationGraph graph, SystemConfig config) {
        return graph.operations().stream().mapToLong(operation -> config.getDuration(operation.type())).sum();
    }

    private static long criticalPathTime(OperationGraph graph, ToLongFunction<Operation> duration) {
        Map<Integer, Long> earliestFinishes = new HashMap<>();
        long longestPath = 0;

        for (Operation operation : graph.operations()) {
            long earliestStart = operation.dependencies().stream()
                    .mapToLong(earliestFinishes::get).max().orElse(0L);
            long earliestFinish = earliestStart + duration.applyAsLong(operation);
            earliestFinishes.put(operation.id(), earliestFinish);
            longestPath = Math.max(longestPath, earliestFinish);
        }
        return longestPath;
    }

    public OptionalDouble speedup() {
        return ratio(sequentialTime, parallelTime);
    }

    public OptionalDouble efficiency() {
        return ratio(sequentialTime, (double) parallelTime * unitLoads.size());
    }

    public OptionalDouble timeSavings() {
        return ratio(sequentialTime - parallelTime, sequentialTime);
    }

    public boolean reachesCriticalPath() {
        return parallelTime == criticalPathTime;
    }

    public long idleTime(UnitLoad load) {
        return parallelTime - load.busyTime();
    }

    public BigInteger totalIdleTime() {
        return BigInteger.valueOf(parallelTime).multiply(BigInteger.valueOf(unitLoads.size()))
                .subtract(BigInteger.valueOf(sequentialTime));
    }

    public OptionalDouble utilization(UnitLoad load) {
        return ratio(load.busyTime(), parallelTime);
    }

    private static OptionalDouble ratio(long numerator, double denominator) {
        return denominator == 0 ? OptionalDouble.empty() : OptionalDouble.of(numerator / denominator);
    }

    public record UnitLoad(OperationUnit unit, long busyTime) {
    }
}
