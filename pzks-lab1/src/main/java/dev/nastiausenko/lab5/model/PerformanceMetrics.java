package dev.nastiausenko.lab5.model;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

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
            busyTimes.merge(execution.unit(), duration, Long::sum);
        }

        List<UnitLoad> loads = result.units().stream()
                .map(unit -> new UnitLoad(unit, busyTimes.getOrDefault(unit, 0L)))
                .toList();
        long criticalPath = criticalPathTime(graph, durations);
        return new PerformanceMetrics(sequential, result.totalTime(), criticalPath, loads);
    }

    private static long criticalPathTime(OperationGraph graph, Map<Integer, Long> durations) {
        Map<Integer, Long> earliestFinishes = new HashMap<>();
        long longestPath = 0;

        for (Operation operation : graph.operations()) {
            long earliestStart = operation.dependencies().stream()
                    .mapToLong(earliestFinishes::get).max().orElse(0L);
            long earliestFinish = earliestStart + durations.get(operation.id());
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
