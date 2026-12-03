package dev.nastiausenko.lab5.graph;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.lab1.lexer.TokenType;
import dev.nastiausenko.lab5.model.Operand;
import dev.nastiausenko.lab5.model.Operation;
import dev.nastiausenko.lab5.model.OperationGraph;
import dev.nastiausenko.lab5.model.OperationType;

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
            throw new IllegalArgumentException("Функція '" + node.getValue() + "' на позиції " + node.getPosition()
                    + " не підтримується системою 84: для неї немає операційного блока.");
        }
        if (node.isLeaf() && (node.getType() == TokenType.NUMBER
                || node.getType() == TokenType.IDENTIFIER || node.getType() == TokenType.CONSTANT)) {
            return new Operand.Value(node.getValue());
        }
        if (node.isUnaryMinus()) {
            Operand value = visit(node.getChildren().get(0), operations);
            return add(OperationType.SUBTRACTION, new Operand.Value("0"), value, operations);
        }

        OperationType type = switch (node.getType()) {
            case PLUS -> OperationType.ADDITION;
            case MINUS -> OperationType.SUBTRACTION;
            case MULTIPLY -> OperationType.MULTIPLICATION;
            case DIVIDE -> OperationType.DIVISION;
            default -> throw new IllegalArgumentException("Непідтримуваний вузол дерева: " + node.getValue());
        };
        if (node.getChildren().size() != 2) {
            throw new IllegalArgumentException("Операція " + node.getValue() + " має містити два операнди");
        }
        Operand left = visit(node.getChildren().get(0), operations);
        Operand right = visit(node.getChildren().get(1), operations);
        return add(type, left, right, operations);
    }

    private Operand.Result add(OperationType type, Operand left, Operand right, List<Operation> operations) {
        int id = operations.size() + 1;
        operations.add(new Operation(id, type, left, right));
        return new Operand.Result(id);
    }
}
