package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.model.Operation;
import dev.nastiausenko.lab5.model.OperationGraph;
import dev.nastiausenko.lab5.model.OperationUnit;
import dev.nastiausenko.lab5.model.SimulationResult;
import dev.nastiausenko.lab5.model.SimulationState;
import dev.nastiausenko.lab5.model.SystemConfig;

import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

public final class BasicOperationScheduler implements OperationScheduler {
    @Override
    public SimulationResult schedule(OperationGraph graph, SystemConfig config) {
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
                    .sorted(Comparator.comparingInt(Operation::id))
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
