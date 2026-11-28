package dev.nastiausenko.lab3;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;

public class EquivalentFormsGenerator {
    private static final int DEFAULT_MAX_FORMS = 12;
    private static final int DEFAULT_MAX_ATTEMPTS = 10_000;

    private final int maxForms;
    private final int maxAttempts;

    public EquivalentFormsGenerator() {
        this(DEFAULT_MAX_FORMS, DEFAULT_MAX_ATTEMPTS);
    }

    public EquivalentFormsGenerator(int maxForms) {
        this(maxForms, DEFAULT_MAX_ATTEMPTS);
    }

    public EquivalentFormsGenerator(int maxForms, int maxAttempts) {
        if (maxForms < 1 || maxAttempts < 1) {
            throw new IllegalArgumentException(
                    "Обмеження пошуку повинні бути додатними"
            );
        }

        this.maxForms = maxForms;
        this.maxAttempts = maxAttempts;
    }

    public Result generate(ExpressionNode root) {
        Objects.requireNonNull(root, "Вхідне дерево не задано");

        Search search = new Search();
        search.add(root.copy());

        while (!search.queue.isEmpty() && !search.truncated) {
            ExpressionNode current = search.queue.remove();

            generateSwaps(current, current, new ArrayList<>(), search);
        }

        return new Result(List.copyOf(search.forms), search.truncated);
    }

    private void generateSwaps(ExpressionNode root, ExpressionNode node, List<Integer> path, Search search) {
        if (search.truncated) {
            return;
        }

        if (isCommutative(node)) {
            generateCandidate(root, path, search);
        }

        for (int i = 0; i < node.getChildren().size(); i++) {
            if (search.truncated) {
                break;
            }

            path.add(i);
            generateSwaps(root, node.getChildren().get(i), path, search);
            path.remove(path.size() - 1);
        }
    }

    private void generateCandidate(ExpressionNode root, List<Integer> path, Search search) {
        if (search.attempts >= maxAttempts) {
            search.truncated = true;
            return;
        }

        search.attempts++;

        ExpressionNode candidate = root.copy();
        ExpressionNode target = findNode(candidate, path);

        Collections.swap(target.getChildren(), 0, 1);

        search.add(candidate);
    }

    private ExpressionNode findNode(ExpressionNode root, List<Integer> path) {
        ExpressionNode current = root;

        for (int index : path) {
            current = current.getChildren().get(index);
        }

        return current;
    }

    private boolean isCommutative(ExpressionNode node) {
        return node.isBinaryOperator(TokenType.PLUS) || node.isBinaryOperator(TokenType.MULTIPLY);
    }

    private final class Search {
        private final Set<String> unique = new HashSet<>();
        private final List<ExpressionNode> forms = new ArrayList<>();
        private final Queue<ExpressionNode> queue = new ArrayDeque<>();

        private int attempts;
        private boolean truncated;

        private void add(ExpressionNode node) {
            String key = node.toInfixString();

            if (unique.contains(key)) {
                return;
            }

            if (forms.size() >= maxForms) {
                truncated = true;
                return;
            }

            unique.add(key);
            forms.add(node);
            queue.add(node);
        }
    }

    public record Result(List<ExpressionNode> forms, boolean truncated) { }
}