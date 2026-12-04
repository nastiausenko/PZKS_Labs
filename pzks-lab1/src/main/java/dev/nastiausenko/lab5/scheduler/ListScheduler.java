package dev.nastiausenko.lab5.scheduler;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.OperationUnit;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.simulation.SimulationState;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

final class ListScheduler {
    private ListScheduler() {
    }

    static SimulationResult schedule(OperationGraph graph, SystemConfig config, Comparator<Operation> priority) {
        validateResources(graph, config);

        SimulationState state = new SimulationState(graph, config);

        while (true) {
            state.completeInstantFunctions();
            startReadyOperations(state, priority);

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

    private static void validateResources(OperationGraph graph, SystemConfig config) {
        for (Operation operation : graph.operations()) {
            boolean requiresUnit = config.getDuration(operation.type()) > 0;
            boolean hasUnits = config.getUnitCount(operation.type()) > 0;

            if (requiresUnit && !hasUnits) {
                throw new IllegalArgumentException("Немає блока для операції " + Operation.label(operation.id())
                        + " (" + operation.type().getSymbol() + ")");
            }
        }
    }

    private static void startReadyOperations(SimulationState state, Comparator<Operation> priority) {
        List<Operation> readyOperations = state.readyOperations().stream().sorted(priority).toList();

        for (Operation operation : readyOperations) {
            findFreeUnit(state, operation).ifPresent(unit -> state.startOperation(operation.id(), unit));
        }
    }

    private static Optional<OperationUnit> findFreeUnit(SimulationState state, Operation operation) {
        return state.units().stream()
                .filter(unit -> unit.type() == operation.type())
                .filter(state::isUnitFree)
                .findFirst();
    }
}