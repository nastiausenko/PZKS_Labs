package dev.nastiausenko.lab5.simulation;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.ToLongFunction;

public record PerformanceMetrics(long sequentialTime, long parallelTime, long criticalPathTime, List<UnitLoad> unitLoads) {
    public PerformanceMetrics {
        unitLoads = List.copyOf(unitLoads);
    }

    public static PerformanceMetrics calculate(OperationGraph graph, SimulationResult result) {
        Map<Integer, Long> durations = new HashMap<>();
        Map<OperationUnit, Long> busyTimes = new HashMap<>();
        long sequentialTime = 0;

        for (ScheduledOperation execution : result.scheduledOperations()) {
            long duration = execution.endTime() - execution.startTime();
            sequentialTime += duration;
            durations.put(execution.operation().id(), duration);

            if (execution.unit() != null) {
                busyTimes.merge(execution.unit(), duration, Long::sum);
            }
        }

        List<UnitLoad> unitLoads = calculateUnitLoads(result.units(), busyTimes);
        long criticalPathTime = calculateCriticalPath(graph, operation -> durations.get(operation.id()));

        return new PerformanceMetrics(sequentialTime, result.totalTime(), criticalPathTime, unitLoads);
    }

    private static List<UnitLoad> calculateUnitLoads(List<OperationUnit> units, Map<OperationUnit, Long> busyTimes) {
        return units.stream()
                .map(unit -> new UnitLoad(unit, busyTimes.getOrDefault(unit, 0L)))
                .toList();
    }

    public static long criticalPathTime(OperationGraph graph, SystemConfig config) {
        return calculateCriticalPath(graph, operation -> config.getDuration(operation.type()));
    }

    public static long sequentialTime(OperationGraph graph, SystemConfig config) {
        return graph.operations().stream().mapToLong(operation -> config.getDuration(operation.type())).sum();
    }

    private static long calculateCriticalPath(OperationGraph graph, ToLongFunction<Operation> durationProvider) {
        Map<Integer, Long> earliestFinishes = new HashMap<>();
        long longestPath = 0;

        for (Operation operation : graph.operations()) {
            long earliestStart = operation.dependencies().stream()
                    .mapToLong(earliestFinishes::get).max().orElse(0L);

            long earliestFinish = earliestStart + durationProvider.applyAsLong(operation);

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

    public OptionalDouble utilization(UnitLoad load) {
        return ratio(load.busyTime(), parallelTime);
    }

    public long idleTime(UnitLoad load) {
        return parallelTime - load.busyTime();
    }

    public BigInteger totalIdleTime() {
        BigInteger totalCapacity = BigInteger.valueOf(parallelTime).multiply(BigInteger.valueOf(unitLoads.size()));
        return totalCapacity.subtract(BigInteger.valueOf(sequentialTime));
    }

    private static OptionalDouble ratio(long numerator, double denominator) {
        return denominator == 0 ? OptionalDouble.empty() : OptionalDouble.of(numerator / denominator);
    }

    public record UnitLoad(OperationUnit unit, long busyTime) {
    }
}