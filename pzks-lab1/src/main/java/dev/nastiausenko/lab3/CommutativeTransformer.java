package dev.nastiausenko.lab3;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionTransformation;
import dev.nastiausenko.lab1.lexer.TokenType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

import static dev.nastiausenko.expression.ExpressionTreeUtils.binary;

public class CommutativeTransformer {
    private static final int DEFAULT_MAX_FORMS = 64;
    private static final int DEFAULT_MAX_OPERATIONS = 256;
    private static final int DEFAULT_MAX_ATTEMPTS = 10_000;

    private static final Comparator<Term> BY_WEIGHT = Comparator
            .comparingInt(Term::weight)
            .thenComparingInt(Term::height)
            .reversed();

    private static final Comparator<Term> BY_BALANCED_WEIGHT = Comparator
            .comparingInt(Term::balancedWeight)
            .thenComparingInt(Term::balancedHeight);

    private static final Comparator<Term> BY_BALANCED_HEIGHT = Comparator
            .comparingInt(Term::balancedHeight)
            .thenComparingInt(Term::balancedWeight);

    private static final Comparator<ExpressionNode> BY_BALANCE = Comparator
            .comparingLong(ExpressionNode::getWeightImbalance)
            .thenComparingInt(ExpressionNode::getHeight)
            .thenComparing(
                    Comparator.comparingInt(ExpressionNode::getWidth).reversed()
            );

    private final CommutativeFormGenerator formGenerator;

    public CommutativeTransformer() {
        this(DEFAULT_MAX_FORMS, DEFAULT_MAX_OPERATIONS, DEFAULT_MAX_ATTEMPTS);
    }

    public CommutativeTransformer(int maxForms, int maxOperations, int maxAttempts) {
        formGenerator = new CommutativeFormGenerator(maxForms, maxOperations, maxAttempts);
    }

    public Result transform(ExpressionNode root) {
        Objects.requireNonNull(root, "Вхідне дерево не задано");

        CommutativeFormGenerator.Result generated = formGenerator.generate(root);
        List<TermGroup> groups = new ArrayList<>();
        Term result = transformNode(root, groups);

        return new Result(
                result.sortedRoot().copy(),
                result.balancedRoot().copy(),
                List.copyOf(groups),
                generated.forms(),
                generated.truncated()
        );
    }

    /** Generates only immediate neighbours, without traversing the whole search space. */
    public ExpressionTransformation.Batch nextForms(ExpressionNode root) {
        return formGenerator.nextForms(Objects.requireNonNull(root, "Вхідне дерево не задано"));
    }

    private Term transformNode(ExpressionNode node, List<TermGroup> groups) {
        if (node.isLeaf()) {
            return new Term(node.copy(), node.copy(), false);
        }

        if (isSum(node)) {
            return transformGroup(node, TokenType.PLUS, groups);
        }

        if (node.isBinaryOperator(TokenType.MULTIPLY)) {
            return transformGroup(node, TokenType.MULTIPLY, groups);
        }

        return transformChildren(node, groups);
    }

    private Term transformGroup(ExpressionNode node, TokenType operator, List<TermGroup> groups) {
        int groupIndex = groups.size();

        List<Term> terms = new ArrayList<>();
        collectTerms(node, false, operator, terms, groups);

        List<Term> sortedTerms = new ArrayList<>(terms);
        sortedTerms.sort(BY_WEIGHT);

        int position = node.getPosition();

        ExpressionNode sortedRoot = buildSorted(sortedTerms, operator, position);
        ExpressionNode balancedRoot = buildBalanced(sortedTerms, operator, position);

        groups.add(groupIndex, new TermGroup(
                node.copy(),
                List.copyOf(terms),
                List.copyOf(sortedTerms),
                balancedRoot
        ));

        return new Term(sortedRoot, balancedRoot, false);
    }

    private Term transformChildren(ExpressionNode node, List<TermGroup> groups) {
        ExpressionNode sorted = copyWithoutChildren(node);
        ExpressionNode balanced = copyWithoutChildren(node);

        for (ExpressionNode child : node.getChildren()) {
            Term transformed = transformNode(child, groups);

            sorted.addChild(transformed.sortedRoot());
            balanced.addChild(transformed.balancedRoot());
        }

        return new Term(sorted, balanced, false);
    }

    private void collectTerms(
            ExpressionNode node,
            boolean negative,
            TokenType operator,
            List<Term> terms,
            List<TermGroup> groups
    ) {
        if (operator == TokenType.PLUS && node.isUnaryMinus()) {
            collectTerms(node.getChildren().get(0), !negative, operator, terms, groups);
            return;
        }

        if (operator == TokenType.PLUS && node.isBinaryOperator(TokenType.MINUS)) {
            collectTerms(node.getChildren().get(0), negative, operator, terms, groups);
            collectTerms(node.getChildren().get(1), !negative, operator, terms, groups);
            return;
        }

        if (node.isBinaryOperator(operator)) {
            for (ExpressionNode child : node.getChildren()) {
                collectTerms(child, negative, operator, terms, groups);
            }
            return;
        }

        Term prepared = transformNode(node, groups);

        terms.add(new Term(prepared.sortedRoot(), prepared.balancedRoot(), negative));
    }

    private ExpressionNode buildSorted(List<Term> terms, TokenType operator, int position) {
        Term first = terms.get(0);

        ExpressionNode root = applySign(
                first.sortedRoot(),
                first.negative(),
                position
        );

        for (int i = 1; i < terms.size(); i++) {
            Term term = terms.get(i);

            TokenType operation = operator;

            if (operator == TokenType.PLUS && term.negative()) {
                operation = TokenType.MINUS;
            }

            root = binary(operation, root, term.sortedRoot(), position);
        }

        return root;
    }

    private ExpressionNode buildBalanced(List<Term> terms, TokenType operator, int position) {
        Term grouped = balanceTerms(terms, operator, position);
        ExpressionNode balanced = materialize(grouped, position);

        if (operator == TokenType.PLUS && areAllNegative(terms)) {
            ExpressionNode alternative = balanceNegativeTerms(terms, position);

            return betterTree(balanced, alternative);
        }

        return balanced;
    }

    private Term balanceTerms(List<Term> terms, TokenType operator, int position) {
        if (terms.size() == 1) {
            return terms.get(0);
        }

        Partition partition = partitionTerms(terms);

        Term left = balanceTerms(partition.left(), operator, position);
        Term right = balanceTerms(partition.right(), operator, position);

        Term balanced = combineTerms(left, right, operator, position);
        Term alternative = balanceByHeight(terms, operator, position);

        return betterGrouping(balanced, alternative);
    }

    private Partition partitionTerms(List<Term> terms) {
        int[] loads = terms.stream()
                .mapToInt(term -> term.balancedWeight() + 1)
                .toArray();

        boolean[] selected = findBalancedSubset(loads);

        List<Term> left = new ArrayList<>();
        List<Term> right = new ArrayList<>();

        for (int i = 0; i < terms.size(); i++) {
            if (selected[i]) {
                left.add(terms.get(i));
            } else {
                right.add(terms.get(i));
            }
        }

        return new Partition(left, right);
    }

    private boolean[] findBalancedSubset(int[] loads) {
        int half = Arrays.stream(loads).sum() / 2;

        int[] previousTerm = new int[half + 1];
        Arrays.fill(previousTerm, -1);

        previousTerm[0] = -2;

        for (int i = 0; i < loads.length; i++) {
            int weight = loads[i];

            for (int load = half; load >= weight; load--) {
                boolean notReached = previousTerm[load] == -1;
                boolean canReach = previousTerm[load - weight] != -1;

                if (notReached && canReach) {
                    previousTerm[load] = i;
                }
            }
        }

        int target = half;

        while (previousTerm[target] == -1) {
            target--;
        }

        return restoreSubset(loads, previousTerm, target);
    }

    private boolean[] restoreSubset(int[] loads, int[] previousTerm, int target) {
        boolean[] selected = new boolean[loads.length];

        while (target > 0) {
            int index = previousTerm[target];

            selected[index] = true;
            target -= loads[index];
        }

        return selected;
    }

    private Term balanceByHeight(List<Term> terms, TokenType operator, int position) {
        PriorityQueue<Term> queue = new PriorityQueue<>(BY_BALANCED_HEIGHT);
        queue.addAll(terms);

        while (queue.size() > 1) {
            Term left = queue.remove();
            Term right = queue.remove();

            queue.add(combineTerms(left, right, operator, position));
        }

        return queue.remove();
    }

    private Term betterGrouping(Term first, Term second) {
        if (branchDifference(first) != branchDifference(second)) {
            return first;
        }

        return BY_BALANCE.compare(second.balancedRoot(), first.balancedRoot()) < 0 ? second : first;
    }

    private boolean areAllNegative(List<Term> terms) {
        return terms.size() > 1 && terms.stream().allMatch(Term::negative);
    }

    private ExpressionNode balanceNegativeTerms(List<Term> terms, int position) {
        List<Term> alternative = new ArrayList<>(terms);

        Term lightest = alternative.stream()
                .min(BY_BALANCED_WEIGHT)
                .orElseThrow();

        int index = alternative.indexOf(lightest);

        ExpressionNode unary = applySign(
                lightest.balancedRoot(),
                true,
                position
        );

        alternative.set(index, new Term(unary, unary, false));

        Term grouped = balanceTerms(alternative, TokenType.PLUS, position);

        return materialize(grouped, position);
    }

    private Term combineTerms(Term left, Term right, TokenType operator, int position) {
        if (left.negative() != right.negative()) {
            return combineDifferentSigns(left, right, position);
        }

        if (left.balancedWeight() < right.balancedWeight()) {
            Term temporary = left;
            left = right;
            right = temporary;
        }

        ExpressionNode parent = binary(
                operator,
                left.balancedRoot(),
                right.balancedRoot(),
                position
        );

        return new Term(parent, parent, left.negative());
    }

    private Term combineDifferentSigns(Term left, Term right, int position) {
        Term positive = left.negative() ? right : left;
        Term negative = left.negative() ? left : right;

        ExpressionNode parent = binary(
                TokenType.MINUS,
                positive.balancedRoot(),
                negative.balancedRoot(),
                position
        );

        return new Term(parent, parent, false);
    }

    private boolean isSum(ExpressionNode node) {
        return node.isBinaryOperator(TokenType.PLUS) || node.isBinaryOperator(TokenType.MINUS) || node.isUnaryMinus();
    }

    private int branchDifference(Term term) {
        List<ExpressionNode> children = term.balancedRoot().getChildren();

        int leftWeight = children.get(0).getOperationCount();
        int rightWeight = children.get(1).getOperationCount();

        return Math.abs(leftWeight - rightWeight);
    }

    private ExpressionNode betterTree(ExpressionNode first, ExpressionNode second) {
        return BY_BALANCE.compare(first, second) <= 0 ? first : second;
    }

    private ExpressionNode materialize(Term term, int position) {
        return applySign(term.balancedRoot(), term.negative(), position);
    }

    private ExpressionNode applySign(ExpressionNode node, boolean negative, int position) {
        if (!negative) {
            return node;
        }

        return new ExpressionNode(
                TokenType.MINUS,
                "unary-",
                position,
                node
        );
    }

    private ExpressionNode copyWithoutChildren(ExpressionNode node) {
        return new ExpressionNode(
                node.getType(),
                node.getValue(),
                node.getPosition()
        );
    }

    public record Term(ExpressionNode sortedRoot, ExpressionNode balancedRoot, boolean negative) {
        public int weight() {
            return sortedRoot.getOperationCount();
        }

        public int height() {
            return sortedRoot.getHeight();
        }

        public int balancedWeight() {
            return balancedRoot.getOperationCount();
        }

        public int balancedHeight() {
            return balancedRoot.getHeight();
        }

        public String expression() {
            return (negative ? "-" : "") + sortedRoot.toInfixString();
        }
    }

    private record Partition(List<Term> left, List<Term> right) { }

    public record TermGroup(ExpressionNode originalRoot, List<Term> terms, List<Term> sortedTerms, ExpressionNode balancedRoot) {
        public String expression() {
            return originalRoot.toInfixString();
        }
    }

    public record Form(ExpressionNode root, int parentIndex, String rule, List<Integer> path) {
        public Form {
            path = List.copyOf(path);
        }
    }

    public record Result(ExpressionNode sortedRoot, ExpressionNode balancedRoot, List<TermGroup> groups,
                         List<Form> forms, boolean truncated) { }
}
