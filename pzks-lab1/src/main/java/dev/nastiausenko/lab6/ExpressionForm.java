package dev.nastiausenko.lab6;

import dev.nastiausenko.expression.ExpressionNode;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public record ExpressionForm(int id, Set<FormSource> sources, ExpressionNode root) {
    public ExpressionForm {
        if (id < 1) {
            throw new IllegalArgumentException("Ідентифікатор форми має бути додатним");
        }

        Objects.requireNonNull(sources, "Джерела форми не задано");
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("Форма має містити хоча б одне джерело");
        }
        sources = Collections.unmodifiableSet(EnumSet.copyOf(sources));
        root = Objects.requireNonNull(root, "Дерево форми не задано").copy();
    }

    public ExpressionForm(int id, FormSource source, ExpressionNode root) {
        this(id, Set.of(source), root);
    }

    public String expression() {
        return root.toInfixString();
    }

    public String label() {
        return (sources.contains(FormSource.DIRECTED_SEARCH) ? "D" : "F") + id;
    }
}
