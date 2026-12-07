package dev.nastiausenko.lab6;

import dev.nastiausenko.lab5.config.SystemConfig;

import java.util.Objects;

public class ExhaustiveFormSearch {
    private final FormEvaluator evaluator = new FormEvaluator();

    public FormSearchResult search(ExpressionFormCollector.Result collected, SystemConfig config) {
        Objects.requireNonNull(collected, "Зібрану множину форм не задано");

        return FormSearchResult.selectBest(evaluator.evaluateAll(collected.forms(), config), collected.truncated());
    }
}
