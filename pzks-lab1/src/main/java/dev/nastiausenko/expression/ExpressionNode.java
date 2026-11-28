package dev.nastiausenko.expression;

import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class ExpressionNode {
    private final TokenType type;
    private final String value;
    private final int position;
    private final List<ExpressionNode> children = new ArrayList<>();

    public ExpressionNode(TokenType type, String value, int position) {
        this.type = type;
        this.value = value;
        this.position = position;
    }

    public ExpressionNode(TokenType type, String value, int position, ExpressionNode... children) {
        this(type, value, position);
        Collections.addAll(this.children, children);
    }

    public TokenType getType() {
        return type;
    }

    public String getValue() {
        return value;
    }

    public int getPosition() {
        return position;
    }

    public List<ExpressionNode> getChildren() {
        return children;
    }

    public void addChild(ExpressionNode child) {
        children.add(child);
    }

    public boolean isLeaf() {
        return children.isEmpty();
    }

    public boolean isUnaryMinus() {
        return "unary-".equals(value) && children.size() == 1;
    }

    public boolean isBinaryOperator(TokenType operator) {
        return type == operator && children.size() == 2;
    }

    public ExpressionNode copy() {
        ExpressionNode copy = new ExpressionNode(type, value, position);

        for (ExpressionNode child : children) {
            copy.addChild(child.copy());
        }

        return copy;
    }

    public String toInfixString() {
        if (isLeaf()) {
            return value;
        }

        if (isUnaryMinus()) {
            return "(-" + children.get(0).toInfixString() + ")";
        }

        if (type == TokenType.FUNCTION) {
            return formatFunction();
        }

        return formatBinaryOperator();
    }

    private String formatFunction() {
        String arguments = children.stream()
                .map(ExpressionNode::toInfixString)
                .collect(Collectors.joining(", "));

        return value + "(" + arguments + ")";
    }

    private String formatBinaryOperator() {
        String left = children.get(0).toInfixString();
        String right = children.get(1).toInfixString();

        return "(" + left + " " + value + " " + right + ")";
    }

    public int getOperationCount() {
        if (isLeaf()) {
            return 0;
        }

        int count = 1;

        for (ExpressionNode child : children) {
            count += child.getOperationCount();
        }

        return count;
    }

    public int getHeight() {
        int height = 0;

        for (ExpressionNode child : children) {
            height = Math.max(height, child.getHeight() + 1);
        }

        return height;
    }

    public int getWidth() {
        return getLevels().stream()
                .mapToInt(List::size)
                .max()
                .orElse(0);
    }

    public long getWeightImbalance() {
        return calculateWeightMetrics().imbalance();
    }

    private WeightMetrics calculateWeightMetrics() {
        if (isLeaf()) {
            return new WeightMetrics(0, 0);
        }

        List<WeightMetrics> childMetrics = children.stream()
                .map(ExpressionNode::calculateWeightMetrics)
                .toList();

        int operations = 1;
        long imbalance = 0;

        for (WeightMetrics metrics : childMetrics) {
            operations += metrics.operations();
            imbalance += metrics.imbalance();
        }

        if (childMetrics.size() == 2) {
            long difference = (long) childMetrics.get(0).operations() - childMetrics.get(1).operations();

            imbalance += difference * difference;
        }

        return new WeightMetrics(operations, imbalance);
    }

    private record WeightMetrics(int operations, long imbalance) { }

    public List<List<ExpressionNode>> getLevels() {
        List<List<ExpressionNode>> levels = new ArrayList<>();
        collectLevels(levels);
        return levels;
    }

    private int collectLevels(List<List<ExpressionNode>> levels) {
        if (isLeaf()) {
            return 0;
        }

        int height = 0;

        for (ExpressionNode child : children) {
            height = Math.max(height, child.collectLevels(levels) + 1);
        }

        while (levels.size() < height) {
            levels.add(new ArrayList<>());
        }

        levels.get(height - 1).add(this);

        return height;
    }
}