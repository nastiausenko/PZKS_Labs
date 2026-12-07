package dev.nastiausenko.expression;

import java.util.List;

/** One local rewrite, before any subsequent transformation is applied. */
public record ExpressionTransformation(ExpressionNode root, String rule, List<Integer> path) {
    public ExpressionTransformation {
        path = List.copyOf(path);
    }

    public record Batch(List<ExpressionTransformation> transformations, int attempts, boolean truncated) {
        public Batch {
            transformations = List.copyOf(transformations);
        }
    }
}
