package dev.nastiausenko.lab6;

import java.util.HashSet;
import java.util.List;

public record FormSearchResult(List<FormEvaluation> evaluations, List<FormEvaluation> bestForms, boolean truncated) {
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
}
