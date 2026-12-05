package dev.nastiausenko.lab6;

import dev.nastiausenko.lab5.config.SystemConfig;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

public class ExhaustiveFormSearch {
    private static final Comparator<FormEvaluation> BY_WORK = Comparator
            .comparingLong((FormEvaluation evaluation) -> evaluation.metrics().sequentialTime())
            .thenComparingInt(evaluation -> evaluation.graph().operations().size());

    private final FormEvaluator evaluator = new FormEvaluator();

    public FormSearchResult search(ExpressionFormCollector.Result collected, SystemConfig config) {
        Objects.requireNonNull(collected, "Зібрану множину форм не задано");

        List<FormEvaluation> evaluations = evaluator.evaluateAll(collected.forms(), config);
        List<FormEvaluation> successful = evaluations.stream().filter(FormEvaluation::successful).toList();
        OptionalLong minParallelTime = successful.stream()
                .mapToLong(evaluation -> evaluation.metrics().parallelTime())
                .min();

        if (minParallelTime.isEmpty()) {
            return new FormSearchResult(evaluations, List.of(), collected.truncated());
        }

        List<FormEvaluation> bestForms = successful.stream()
                .filter(evaluation -> evaluation.metrics().parallelTime() == minParallelTime.getAsLong())
                .sorted(BY_WORK)
                .toList();

        return new FormSearchResult(evaluations, bestForms, collected.truncated());
    }
}
