package dev.nastiausenko.lab5.graph;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class OperationGraphBuilder {
    public OperationGraph build(ExpressionNode root) {
        Objects.requireNonNull(root, "Дерево виразу не задано");

        List<Operation> operations = new ArrayList<>();
        Operand result = visit(root, operations);

        return new OperationGraph(operations, result);
    }

    private Operand visit(ExpressionNode node, List<Operation> operations) {
        if (node.getType() == TokenType.FUNCTION) {
            return visitFunction(node, operations);
        }

        if (isValue(node)) {
            return new Operand.Value(node.getValue());
        }

        if (node.isUnaryMinus()) {
            return visitUnaryMinus(node, operations);
        }

        return visitBinaryOperation(node, operations);
    }

    private boolean isValue(ExpressionNode node) {
        return node.isLeaf() && switch (node.getType()) {
            case NUMBER, IDENTIFIER, CONSTANT -> true;
            default -> false;
        };
    }

    private Operand.Result visitFunction(ExpressionNode node, List<Operation> operations) {
        List<Operand> arguments = node.getChildren().stream().map(child -> visit(child, operations)).toList();
        return addOperation(OperationType.FUNCTION, node.getValue(), arguments, operations);
    }

    private Operand.Result visitUnaryMinus(ExpressionNode node, List<Operation> operations) {
        Operand operand = visit(node.getChildren().get(0), operations);
        return addOperation(OperationType.SUBTRACTION, new Operand.Value("0"), operand, operations);
    }

    private Operand.Result visitBinaryOperation(ExpressionNode node, List<Operation> operations) {
        OperationType type = resolveOperationType(node);

        if (node.getChildren().size() != 2) {
            throw new IllegalArgumentException("Операція " + node.getValue() + " має містити два операнди");
        }

        Operand left = visit(node.getChildren().get(0), operations);
        Operand right = visit(node.getChildren().get(1), operations);

        return addOperation(type, left, right, operations);
    }

    private OperationType resolveOperationType(ExpressionNode node) {
        return switch (node.getType()) {
            case PLUS -> OperationType.ADDITION;
            case MINUS -> OperationType.SUBTRACTION;
            case MULTIPLY -> OperationType.MULTIPLICATION;
            case DIVIDE -> OperationType.DIVISION;
            default -> throw new IllegalArgumentException("Непідтримуваний вузол дерева: " + node.getValue());
        };
    }

    private Operand.Result addOperation(OperationType type, Operand left, Operand right, List<Operation> operations) {
        return addOperation(type, null, List.of(left, right), operations);
    }

    private Operand.Result addOperation(OperationType type, String functionName, List<Operand> operands, List<Operation> operations) {
        int id = operations.size() + 1;
        operations.add(new Operation(id, type, functionName, operands));
        return new Operand.Result(id);
    }
}