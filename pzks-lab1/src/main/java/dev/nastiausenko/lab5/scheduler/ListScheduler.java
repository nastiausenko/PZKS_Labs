package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.OperationUnit;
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
            if (config.getUnitCount(operation.type()) == 0) {
                throw new IllegalArgumentException("Немає блока для операції " + Operation.label(operation.id())
                        + " (" + operation.type().getSymbol() + ")");
            }
        }

        SimulationState state = new SimulationState(graph, config);
        int remainingToStart = graph.operations().size();
        while (true) {
            List<Operation> ready = state.readyOperations().stream()
                    .sorted(priority)
                    .toList();
            for (Operation operation : ready) {
                OperationUnit unit = state.units().stream()
                        .filter(candidate -> candidate.type() == operation.type() && state.isUnitFree(candidate))
                        .findFirst().orElse(null);
                if (unit != null) {
                    state.startOperation(operation.id(), unit);
                    remainingToStart--;
                }
            }

            OptionalLong nextCompletion = state.nextCompletionTime();
            if (nextCompletion.isEmpty()) {
                if (remainingToStart != 0) {
                    throw new IllegalStateException("Моделювання зупинилося до завершення всіх операцій");
                }
                return new SimulationResult(state.units(), state.scheduledOperations(), state.currentTime());
            }
            state.advanceTo(nextCompletion.getAsLong());
        }
    }
}
