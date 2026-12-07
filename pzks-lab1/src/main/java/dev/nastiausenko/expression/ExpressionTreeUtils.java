package dev.nastiausenko.expression;

import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.List;

public final class ExpressionTreeUtils {
    private ExpressionTreeUtils() { }

    public static ExpressionNode binary(TokenType type, ExpressionNode left, ExpressionNode right, int position) {
        String value = switch (type) {
            case PLUS -> "+";
            case MINUS -> "-";
            case MULTIPLY -> "*";
            default -> throw new IllegalArgumentException("Неочікувана операція: " + type);
        };

        return new ExpressionNode(type, value, position, left, right);
    }

    public static ExpressionNode replace(ExpressionNode root, List<Integer> path, ExpressionNode replacement) {
        if (path.isEmpty()) {
            return replacement;
        }

        ExpressionNode copy = root.copy();
        ExpressionNode parent = copy;

        for (int i = 0; i < path.size() - 1; i++) {
            parent = parent.getChildren().get(path.get(i));
        }

        parent.getChildren().set(path.get(path.size() - 1), replacement);
        return copy;
    }

    /** Ordered tree identity; positions in the input string are deliberately ignored. */
    public record Structure(TokenType type, String value, List<Structure> children) {
        public static Structure of(ExpressionNode node) {
            return new Structure(node.getType(), node.getValue(),
                    node.getChildren().stream().map(Structure::of).toList());
        }
    }
}
