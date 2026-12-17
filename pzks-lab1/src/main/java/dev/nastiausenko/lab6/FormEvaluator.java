package dev.nastiausenko.lab6;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationGraphBuilder;
import dev.nastiausenko.lab5.scheduler.CriticalPathScheduler;
import dev.nastiausenko.lab5.simulation.SimulationResult;

import java.util.List;
import java.util.Objects;

public class FormEvaluator {
    private final OperationGraphBuilder graphBuilder = new OperationGraphBuilder();
    private final CriticalPathScheduler scheduler = new CriticalPathScheduler();

    public FormEvaluation evaluate(ExpressionForm form, SystemConfig config) {
        Objects.requireNonNull(form, "Форму виразу не задано");
        Objects.requireNonNull(config, "Конфігурацію системи не задано");

        OperationGraph graph = graphBuilder.build(form.root());
        SimulationResult simulationResult;

        try {
            simulationResult = scheduler.schedule(graph, config);
        } catch (IllegalArgumentException exception) {
            return FormEvaluation.failed(form, graph, exception.getMessage());
        }

        return new FormEvaluation(form, graph, simulationResult);
    }

    public List<FormEvaluation> evaluateAll(List<ExpressionForm> forms, SystemConfig config) {
        Objects.requireNonNull(forms, "Множину форм не задано");
        Objects.requireNonNull(config, "Конфігурацію системи не задано");

        return forms.stream().map(form -> evaluate(form, config)).toList();
    }
}
