package dev.nastiausenko.lab6;

import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab5.simulation.SimulationResult;

import java.util.Objects;

public record FormEvaluation(ExpressionForm form, OperationGraph graph, SimulationResult simulationResult,
                             PerformanceMetrics metrics, String error) {
    public FormEvaluation {
        Objects.requireNonNull(form, "Форму виразу не задано");
        Objects.requireNonNull(graph, "Граф операцій не задано");

        if (error == null) {
            Objects.requireNonNull(simulationResult, "Результат моделювання не задано");
            Objects.requireNonNull(metrics, "Показники продуктивності не задано");
        } else if (error.isBlank() || simulationResult != null || metrics != null) {
            throw new IllegalArgumentException(
                    "Для невдалої оцінки потрібен опис помилки без результату моделювання й метрик");
        }
    }

    public FormEvaluation(ExpressionForm form, OperationGraph graph, SimulationResult simulationResult) {
        this(form, graph, simulationResult, PerformanceMetrics.calculate(graph, simulationResult), null);
    }

    public static FormEvaluation failed(ExpressionForm form, OperationGraph graph, String error) {
        return new FormEvaluation(form, graph, null, null, Objects.requireNonNull(error, "Опис помилки не задано"));
    }

    public boolean successful() {
        return error == null;
    }
}
