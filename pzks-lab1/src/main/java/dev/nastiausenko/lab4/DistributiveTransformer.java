package dev.nastiausenko.lab4;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionTransformation;
import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static dev.nastiausenko.expression.ExpressionTreeUtils.replace;

public class DistributiveTransformer {
    private static final int LEFT = 0;
    private static final int RIGHT = 1;

    private static final int DEFAULT_MAX_FORMS = 64;
    private static final int DEFAULT_MAX_OPERATIONS = 256;
    private static final int DEFAULT_MAX_ATTEMPTS = 10_000;

    private static final Comparator<ExpressionNode> BY_PARALLELISM = Comparator
            .comparingInt(ExpressionNode::getHeight)
            .thenComparing(Comparator.comparingInt(ExpressionNode::getWidth).reversed())
            .thenComparingInt(ExpressionNode::getOperationCount);

    private final int maxForms;
    private final int maxOperations;
    private final int maxAttempts;

    public DistributiveTransformer() {
        this(DEFAULT_MAX_FORMS, DEFAULT_MAX_OPERATIONS, DEFAULT_MAX_ATTEMPTS);
    }

    public DistributiveTransformer(int maxForms, int maxOperations, int maxAttempts) {
        if (maxForms < 1 || maxOperations < 1 || maxAttempts < 1) {
            throw new IllegalArgumentException();
        }

        this.maxForms = maxForms;
        this.maxOperations = maxOperations;
        this.maxAttempts = maxAttempts;
    }

    public Result transform(ExpressionNode root) {
        Objects.requireNonNull(root, "Вхідне дерево не задано");

        Search search = new Search(root);

        for (int i = 0; i < search.forms.size() && !search.stopped; i++) {
            ExpressionNode current = search.forms.get(i).root();

            generateExpansions(current, current, new ArrayList<>(), i, search);
        }

        return new Result(List.copyOf(search.forms), search.truncated);
    }

    /** Generates only one-step expansions, reusing the same rules as the full traversal. */
    public ExpressionTransformation.Batch nextForms(ExpressionNode root) {
        Objects.requireNonNull(root, "Вхідне дерево не задано");
        Search search = new Search(root);
        generateExpansions(root, root, new ArrayList<>(), 0, search);
        List<ExpressionTransformation> transformations = search.forms.stream().skip(1)
                .map(form -> new ExpressionTransformation(form.root(), form.rule(), form.path())).toList();
        return new ExpressionTransformation.Batch(transformations, search.attempts, search.truncated);
    }

    private void generateExpansions(ExpressionNode root, ExpressionNode node,
                                    List<Integer> path, int parentIndex, Search search) {
        if (search.stopped) {
            return;
        }

        if (node.isBinaryOperator(TokenType.MULTIPLY)) {
            for (int side = LEFT; side <= RIGHT && !search.stopped; side++) {
                ExpressionNode operand = node.getChildren().get(side);

                if (isSumOrDifference(operand)) {
                    search.addExpansion(root, node, path, side, parentIndex);
                }
            }
        }

        for (int i = 0; i < node.getChildren().size() && !search.stopped; i++) {
            path.add(i);
            generateExpansions(root, node.getChildren().get(i), path, parentIndex, search);
            path.remove(path.size() - 1);
        }
    }

    private boolean isSumOrDifference(ExpressionNode node) {
        return node.isBinaryOperator(TokenType.PLUS) || node.isBinaryOperator(TokenType.MINUS);
    }

    private ExpressionNode expand(ExpressionNode product, int side) {
        ExpressionNode left = product.getChildren().get(LEFT);
        ExpressionNode right = product.getChildren().get(RIGHT);

        if (side == LEFT) {
            return distribute(product, left, right, LEFT);
        }

        return distribute(product, right, left, RIGHT);
    }

    private ExpressionNode distribute(ExpressionNode product, ExpressionNode sum, ExpressionNode factor, int side) {
        ExpressionNode first = sum.getChildren().get(LEFT);
        ExpressionNode second = sum.getChildren().get(RIGHT);

        ExpressionNode firstProduct;
        ExpressionNode secondProduct;

        if (side == LEFT) {
            firstProduct = multiply(product, first, factor);
            secondProduct = multiply(product, second, factor);
        } else {
            firstProduct = multiply(product, factor, first);
            secondProduct = multiply(product, factor, second);
        }

        return new ExpressionNode(
                sum.getType(),
                sum.getValue(),
                sum.getPosition(),
                firstProduct,
                secondProduct
        );
    }

    private ExpressionNode multiply(ExpressionNode source, ExpressionNode left, ExpressionNode right) {
        return new ExpressionNode(
                TokenType.MULTIPLY,
                "*",
                source.getPosition(),
                left.copy(),
                right.copy()
        );
    }

    private final class Search {
        private final List<Form> forms = new ArrayList<>();
        private final Set<String> unique = new HashSet<>();
        private final int operationLimit;

        private int attempts;
        private boolean truncated;
        private boolean stopped;

        private Search(ExpressionNode root) {
            operationLimit = Math.max(maxOperations, root.getOperationCount());

            forms.add(new Form(root.copy(), -1, "Паралельна форма ЛР-2", List.of()));
            unique.add(root.toInfixString());
        }

        private void addExpansion(ExpressionNode root, ExpressionNode node, List<Integer> path, int side, int parentIndex) {
            if (attempts >= maxAttempts) {
                stop();
                return;
            }

            attempts++;

            int addedOperations = 1 + node.getChildren().get(1 - side).getOperationCount();

            if ((long) root.getOperationCount() + addedOperations > operationLimit) {
                truncated = true;
                return;
            }

            ExpressionNode candidate = replace(root, path, expand(node, side));
            String key = candidate.toInfixString();

            if (unique.contains(key)) {
                return;
            }

            if (forms.size() >= maxForms) {
                stop();
                return;
            }

            String rule = side == LEFT ? "Розкриття лівих дужок" : "Розкриття правих дужок";

            unique.add(key);
            forms.add(new Form(candidate, parentIndex, rule, path));
        }

        private void stop() {
            truncated = true;
            stopped = true;
        }
    }

    public record Form(ExpressionNode root, int parentIndex, String rule, List<Integer> path) {
        public Form {
            path = List.copyOf(path);
        }
    }

    public record Result(List<Form> forms, boolean truncated) {

        public Form bestForm() {
            return forms.stream().min(Comparator.comparing(Form::root, BY_PARALLELISM)).orElseThrow();
        }
    }
}
