package dev.nastiausenko.lab6;

import dev.nastiausenko.expression.ExpressionNode;

import java.util.Objects;

public record ExpressionForm(int id, FormSource source, ExpressionNode root) {
    public ExpressionForm {
        if (id < 1) {
            throw new IllegalArgumentException("Ідентифікатор форми має бути додатним");
        }

        Objects.requireNonNull(source, "Джерело форми не задано");
        root = Objects.requireNonNull(root, "Дерево форми не задано").copy();
    }

    public String expression() {
        return root.toInfixString();
    }
}
