package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.simulation.SimulationState;
import dev.nastiausenko.lab5.config.SystemConfig;

import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

final class ListScheduler {
    private ListScheduler() { }

    static SimulationResult schedule(OperationGraph graph, SystemConfig config, Comparator<Operation> priority) {
        for (Operation operation : graph.operations()) {
            if (config.getDuration(operation.type()) > 0 && config.getUnitCount(operation.type()) == 0) {
                throw new IllegalArgumentException("Немає блока для операції " + Operation.label(operation.id())
                        + " (" + operation.type().getSymbol() + ")");
            }
        }

        SimulationState state = new SimulationState(graph, config);
        while (true) {
            state.completeInstantFunctions();
            List<Operation> ready = state.readyOperations().stream()
                    .sorted(priority)
                    .toList();
            for (Operation operation : ready) {
                state.units().stream()
                        .filter(candidate -> candidate.type() == operation.type() && state.isUnitFree(candidate))
                        .findFirst().ifPresent(unit -> state.startOperation(operation.id(), unit));
            }

            OptionalLong nextCompletion = state.nextCompletionTime();
            if (nextCompletion.isEmpty()) {
                if (state.hasUnscheduledOperations()) {
                    throw new IllegalStateException("Моделювання зупинилося до завершення всіх операцій");
                }
                return new SimulationResult(state.units(), state.scheduledOperations(), state.currentTime());
            }
            state.advanceTo(nextCompletion.getAsLong());
        }
    }
}
