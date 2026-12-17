package dev.nastiausenko.lab3;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionTransformation;
import dev.nastiausenko.lab1.lexer.TokenType;
import dev.nastiausenko.lab3.CommutativeTransformer.Form;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static dev.nastiausenko.expression.ExpressionTreeUtils.binary;
import static dev.nastiausenko.expression.ExpressionTreeUtils.replace;

final class CommutativeFormGenerator {
    private final int maxForms;
    private final int maxOperations;
    private final int maxAttempts;

    CommutativeFormGenerator(int maxForms, int maxOperations, int maxAttempts) {
        if (maxForms < 1 || maxOperations < 1 || maxAttempts < 1) {
            throw new IllegalArgumentException("Межі генерації мають бути додатними");
        }

        this.maxForms = maxForms;
        this.maxOperations = maxOperations;
        this.maxAttempts = maxAttempts;
    }

    Result generate(ExpressionNode root) {
        Search search = new Search(root);

        for (int i = 0; i < search.forms.size() && !search.stopped; i++) {
            ExpressionNode current = search.forms.get(i).root();
            generateAtNode(current, current, new ArrayList<>(), i, search);
        }

        return new Result(List.copyOf(search.forms), search.truncated);
    }

    ExpressionTransformation.Batch nextForms(ExpressionNode root) {
        Search search = new Search(root);
        generateAtNode(root, root, new ArrayList<>(), 0, search);
        List<ExpressionTransformation> transformations = search.forms.stream().skip(1)
                .map(form -> new ExpressionTransformation(form.root(), form.rule(), form.path())).toList();
        return new ExpressionTransformation.Batch(transformations, search.attempts, search.truncated);
    }

    private void generateAtNode(ExpressionNode root, ExpressionNode node, List<Integer> path,
                                int parentIndex, Search search) {
        if (search.stopped) {
            return;
        }

        if (isAdditive(node) || node.isBinaryOperator(TokenType.MULTIPLY)) {
            generateBinaryForms(root, node, path, parentIndex, search);
        } else if (node.isUnaryMinus()) {
            generateUnaryForms(root, node, path, parentIndex, search);
        }

        for (int i = 0; i < node.getChildren().size() && !search.stopped; i++) {
            path.add(i);
            generateAtNode(root, node.getChildren().get(i), path, parentIndex, search);
            path.remove(path.size() - 1);
        }
    }

    private void generateBinaryForms(ExpressionNode root, ExpressionNode node, List<Integer> path,
                                     int parentIndex, Search search) {
        ExpressionNode left = node.getChildren().get(0);
        ExpressionNode right = node.getChildren().get(1);
        TokenType operator = node.getType();
        int position = node.getPosition();

        if (node.isBinaryOperator(TokenType.MINUS)) {
            search.add(root, path, parentIndex, "Перестановка доданків зі збереженням знаків",
                    () -> binary(TokenType.PLUS, negate(right, position), left.copy(), position));
        } else {
            search.add(root, path, parentIndex, "Комутативний закон",
                    () -> binary(operator, right.copy(), left.copy(), position));
        }

        if (belongsToSameGroup(node, left)) {
            search.add(root, path, parentIndex, "Асоціативний закон: групування праворуч",
                    () -> regroupRight(node));
        }

        if (belongsToSameGroup(node, right)) {
            search.add(root, path, parentIndex, "Асоціативний закон: групування ліворуч",
                    () -> regroupLeft(node));
        }

        if (isAdditive(node) && right.isUnaryMinus()) {
            search.add(root, path, parentIndex, "Урахування знака правого доданка",
                    () -> binary(oppositeSign(operator), left.copy(),
                            right.getChildren().get(0).copy(), position));
        }

        if (node.isBinaryOperator(TokenType.MINUS) && left.isUnaryMinus()) {
            search.add(root, path, parentIndex, "Групування від'ємних доданків",
                    () -> negate(binary(TokenType.PLUS, left.getChildren().get(0).copy(),
                            right.copy(), position), position));
        }
    }

    private void generateUnaryForms(ExpressionNode root, ExpressionNode node, List<Integer> path,
                                    int parentIndex, Search search) {
        ExpressionNode child = node.getChildren().get(0);
        int position = node.getPosition();

        if (child.isUnaryMinus()) {
            search.add(root, path, parentIndex, "Подвійний мінус",
                    () -> child.getChildren().get(0).copy());
        } else if (child.isBinaryOperator(TokenType.PLUS)) {
            search.add(root, path, parentIndex, "Урахування мінуса перед сумою",
                    () -> binary(TokenType.MINUS, negate(child.getChildren().get(0), position),
                            child.getChildren().get(1).copy(), position));
        } else if (child.isBinaryOperator(TokenType.MINUS)) {
            search.add(root, path, parentIndex, "Урахування мінуса перед різницею",
                    () -> binary(TokenType.MINUS, child.getChildren().get(1).copy(),
                            child.getChildren().get(0).copy(), position));
        }
    }

    private ExpressionNode regroupRight(ExpressionNode node) {
        ExpressionNode left = node.getChildren().get(0);
        ExpressionNode right = node.getChildren().get(1);
        int position = node.getPosition();

        TokenType innerOperator = left.isBinaryOperator(TokenType.MINUS)
                ? oppositeSign(node.getType()) : node.getType();

        ExpressionNode inner = binary(innerOperator, left.getChildren().get(1).copy(), right.copy(), position);

        return binary(left.getType(), left.getChildren().get(0).copy(), inner, position);
    }

    private ExpressionNode regroupLeft(ExpressionNode node) {
        ExpressionNode left = node.getChildren().get(0);
        ExpressionNode right = node.getChildren().get(1);
        int position = node.getPosition();

        TokenType outerOperator = node.isBinaryOperator(TokenType.MINUS)
                ? oppositeSign(right.getType()) : right.getType();

        ExpressionNode inner = binary(node.getType(), left.copy(), right.getChildren().get(0).copy(), position);

        return binary(outerOperator, inner, right.getChildren().get(1).copy(), position);
    }

    private boolean isAdditive(ExpressionNode node) {
        return node.isBinaryOperator(TokenType.PLUS) || node.isBinaryOperator(TokenType.MINUS);
    }

    private boolean belongsToSameGroup(ExpressionNode parent, ExpressionNode child) {
        return isAdditive(parent) ? isAdditive(child) : child.isBinaryOperator(TokenType.MULTIPLY);
    }

    private TokenType oppositeSign(TokenType type) {
        return type == TokenType.PLUS ? TokenType.MINUS : TokenType.PLUS;
    }

    private ExpressionNode negate(ExpressionNode node, int position) {
        if (node.isUnaryMinus()) {
            return node.getChildren().get(0).copy();
        }

        return new ExpressionNode(TokenType.MINUS, "unary-", position, node.copy());
    }

    private ExpressionNode removeDoubleNegation(ExpressionNode node) {
        node.getChildren().replaceAll(this::removeDoubleNegation);

        if (node.isUnaryMinus() && node.getChildren().get(0).isUnaryMinus()) {
            return node.getChildren().get(0).getChildren().get(0);
        }

        return node;
    }

    private ExpressionNode findParent(ExpressionNode root, List<Integer> path) {
        ExpressionNode parent = root;

        for (int i = 0; i < path.size() - 1; i++) {
            parent = parent.getChildren().get(path.get(i));
        }

        return parent;
    }

    private ExpressionNode normalizeReplacement(ExpressionNode root, ExpressionNode replacement,
                                                List<Integer> path) {
        ExpressionNode changed = removeDoubleNegation(replacement);

        while (!path.isEmpty() && changed.isUnaryMinus()) {
            ExpressionNode parent = findParent(root, path);

            if (!parent.isUnaryMinus()) {
                break;
            }

            changed = changed.getChildren().get(0);
            path.remove(path.size() - 1);
        }

        return changed;
    }

    private final class Search {
        private final List<Form> forms = new ArrayList<>();
        private final Set<String> uniqueKeys = new HashSet<>();
        private final int operationLimit;

        private int attempts;
        private boolean truncated;
        private boolean stopped;

        private Search(ExpressionNode root) {
            operationLimit = Math.max(maxOperations, root.getOperationCount());

            forms.add(new Form(root.copy(), -1, "Вхідна форма ЛР-3", List.of()));
            uniqueKeys.add(root.toInfixString());
        }

        private void add(ExpressionNode root, List<Integer> path, int parentIndex,
                         String rule, Supplier<ExpressionNode> replacement) {
            if (!canAttempt()) {
                return;
            }

            List<Integer> changedPath = new ArrayList<>(path);
            ExpressionNode changed = normalizeReplacement(root, replacement.get(), changedPath);
            ExpressionNode candidate = replace(root, changedPath, changed);

            if (candidate.getOperationCount() > operationLimit) {
                truncated = true;
                return;
            }

            String key = candidate.toInfixString();

            if (uniqueKeys.contains(key)) {
                return;
            }

            if (forms.size() >= maxForms) {
                stop();
                return;
            }

            uniqueKeys.add(key);
            forms.add(new Form(candidate, parentIndex, rule, changedPath));
        }

        private boolean canAttempt() {
            if (stopped) {
                return false;
            }

            if (attempts >= maxAttempts) {
                stop();
                return false;
            }

            attempts++;
            return true;
        }

        private void stop() {
            stopped = true;
            truncated = true;
        }
    }

    record Result(List<Form> forms, boolean truncated) { }
}
