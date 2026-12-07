package dev.nastiausenko.lab6;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

public record FormSearchResult(List<FormEvaluation> evaluations, List<FormEvaluation> bestForms, boolean truncated) {
    public static final Comparator<FormEvaluation> BY_PERFORMANCE = Comparator
            .comparingLong((FormEvaluation evaluation) -> evaluation.metrics().parallelTime())
            .thenComparingLong(evaluation -> evaluation.metrics().sequentialTime())
            .thenComparingInt(evaluation -> evaluation.graph().operations().size());

    public FormSearchResult {
        evaluations = List.copyOf(evaluations);
        bestForms = List.copyOf(bestForms);

        if (!new HashSet<>(evaluations).containsAll(bestForms)) {
            throw new IllegalArgumentException("Найкращі форми мають належати до дослідженої множини");
        }
        if (bestForms.stream().anyMatch(evaluation -> !evaluation.successful())) {
            throw new IllegalArgumentException("Найкращою може бути лише успішно змодельована форма");
        }
    }

    public static FormSearchResult selectBest(List<FormEvaluation> evaluations, boolean truncated) {
        List<FormEvaluation> successful = evaluations.stream().filter(FormEvaluation::successful)
                .sorted(BY_PERFORMANCE).toList();
        List<FormEvaluation> best = successful.isEmpty() ? List.of() : successful.stream()
                .filter(evaluation -> evaluation.metrics().parallelTime()
                        == successful.get(0).metrics().parallelTime()).toList();
        return new FormSearchResult(evaluations, best, truncated);
    }
}
