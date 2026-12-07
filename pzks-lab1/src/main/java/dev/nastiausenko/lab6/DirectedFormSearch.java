package dev.nastiausenko.lab6;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionTransformation;
import dev.nastiausenko.expression.ExpressionTreeUtils.Structure;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.OperationGraphBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/** Bounded best-first search with on-demand local rewrites and architecture-aware priorities. */
public final class DirectedFormSearch {
    private static final int EXPLORATION_INTERVAL = 8;
    private static final Comparator<Candidate> BY_DEPTH = Comparator
            .comparingInt((Candidate candidate) -> candidate.step().depth())
            .thenComparingInt(candidate -> candidate.form().id());
    private static final Comparator<Candidate> BY_ESTIMATE = Comparator
            .comparingLong((Candidate candidate) -> candidate.step().estimate().estimatedTime())
            .thenComparingLong(candidate -> candidate.step().estimate().lowerBound())
            .thenComparingLong(candidate -> candidate.step().estimate().sequentialTime())
            .thenComparingInt(candidate -> candidate.step().estimate().operations())
            .thenComparingInt(candidate -> candidate.step().depth())
            .thenComparingInt(candidate -> candidate.form().id());

    private final Limits limits;

    public DirectedFormSearch() {
        this(new Limits(256, 4096, 256, 100_000));
    }

    public DirectedFormSearch(Limits limits) {
        this.limits = Objects.requireNonNull(limits, "Межі пошуку не задано");
    }

    public Result search(ExpressionNode parallel, SystemConfig config) {
        Objects.requireNonNull(parallel, "Паралельну форму ЛР-2 не задано");
        Objects.requireNonNull(config, "Конфігурацію системи не задано");
        return new Search(parallel, config).run();
    }

    private final class Search {
        private final SystemConfig config;
        private final FormEvaluator evaluator = new FormEvaluator();
        private final OperationGraphBuilder graphBuilder = new OperationGraphBuilder();
        private final PriorityQueue<Candidate> frontier = new PriorityQueue<>(BY_ESTIMATE);
        private final Set<Structure> seen = new HashSet<>();
        private final List<FormEvaluation> evaluations = new ArrayList<>();
        private final List<Step> steps = new ArrayList<>();
        private final EnumSet<StopReason> reasons = EnumSet.noneOf(StopReason.class);
        private final int operationLimit;
        private int attempts;
        private int expanded;
        private int duplicates;

        private Search(ExpressionNode root, SystemConfig config) {
            this.config = config;
            operationLimit = Math.max(limits.maxOperations(), root.getOperationCount());
            add(root, null, "Паралельна форма ЛР-2", List.of());
        }

        private Result run() {
            while (!frontier.isEmpty() && evaluations.size() < limits.maxEvaluations()) {
                Candidate current = nextCandidate();
                steps.add(current.step());
                evaluations.add(evaluator.evaluate(current.form(), config));

                // These estimates cannot safely prune descendants: a rewrite may
                // reduce the critical path or change the operation-type demand.
                if (seen.size() >= limits.maxCandidates()) {
                    reasons.add(StopReason.CANDIDATES);
                    continue;
                }
                if (attempts >= limits.maxAttempts()) {
                    reasons.add(StopReason.ATTEMPTS);
                    continue;
                }

                expanded++;
                ExpressionTransformation.Batch commutative = new CommutativeTransformer(
                        limits.maxCandidates() + 1, operationLimit, limits.maxAttempts() - attempts)
                        .nextForms(current.form().root());
                accept(commutative, current, "ЛР-3: ");

                if (attempts < limits.maxAttempts() && seen.size() < limits.maxCandidates()) {
                    ExpressionTransformation.Batch distributive = new DistributiveTransformer(
                            limits.maxCandidates() + 1, operationLimit, limits.maxAttempts() - attempts)
                            .nextForms(current.form().root());
                    accept(distributive, current, "ЛР-4: ");
                } else {
                    reasons.add(attempts >= limits.maxAttempts() ? StopReason.ATTEMPTS : StopReason.CANDIDATES);
                }
            }

            if (!frontier.isEmpty()) {
                reasons.add(StopReason.EVALUATIONS);
            }
            return new Result(FormSearchResult.selectBest(evaluations, !reasons.isEmpty()), steps,
                    seen.size(), expanded, attempts, duplicates, frontier.size(), reasons);
        }

        private Candidate nextCandidate() {
            // Occasionally inspect a shallow alternative so an inaccurate
            // resource forecast cannot indefinitely starve another grouping.
            if ((evaluations.size() + 1) % EXPLORATION_INTERVAL == 0) {
                Candidate candidate = frontier.stream().min(BY_DEPTH).orElseThrow();
                frontier.remove(candidate);
                return candidate;
            }
            return frontier.remove();
        }

        private void accept(ExpressionTransformation.Batch batch, Candidate parent, String prefix) {
            attempts += batch.attempts();
            if (batch.truncated()) {
                reasons.add(StopReason.REWRITES);
            }
            for (ExpressionTransformation transformation : batch.transformations()) {
                add(transformation.root(), parent, prefix + transformation.rule(), transformation.path());
            }
        }

        private void add(ExpressionNode root, Candidate parent, String rule, List<Integer> path) {
            Structure key = Structure.of(root);
            if (seen.contains(key)) {
                duplicates++;
                return;
            }
            if (seen.size() >= limits.maxCandidates()) {
                reasons.add(StopReason.CANDIDATES);
                return;
            }
            seen.add(key);
            Set<FormSource> sources = parent == null
                    ? EnumSet.of(FormSource.LAB2_PARALLEL, FormSource.DIRECTED_SEARCH)
                    : EnumSet.of(FormSource.DIRECTED_SEARCH);
            ExpressionForm form = new ExpressionForm(seen.size(), sources, root);
            ArchitectureEstimate estimate = ArchitectureEstimate.calculate(graphBuilder.build(form.root()), config);
            Step step = new Step(form.id(), parent == null ? 0 : parent.form().id(), rule, path,
                    parent == null ? 0 : parent.step().depth() + 1, estimate);
            frontier.add(new Candidate(form, step));
        }
    }

    public record Limits(int maxEvaluations, int maxCandidates, int maxOperations, int maxAttempts) {
        public Limits {
            if (maxEvaluations < 1 || maxCandidates < 1 || maxCandidates == Integer.MAX_VALUE
                    || maxOperations < 1 || maxAttempts < 1) {
                throw new IllegalArgumentException("Межі направленого пошуку мають бути додатними");
            }
        }
    }

    public enum StopReason {
        EVALUATIONS("кількість моделювань"), CANDIDATES("кількість кандидатів"),
        ATTEMPTS("кількість спроб перетворення"), REWRITES("межі генерації сусідніх форм");

        private final String label;

        StopReason(String label) { this.label = label; }

        public String label() { return label; }
    }

    public record Step(int formId, int parentId, String rule, List<Integer> path,
                       int depth, ArchitectureEstimate estimate) {
        public Step { path = List.copyOf(path); }
    }

    private record Candidate(ExpressionForm form, Step step) { }

    public record Result(FormSearchResult searchResult, List<Step> steps, int generatedForms,
                         int expandedForms, int attempts, int duplicates, int pendingForms,
                         Set<StopReason> stopReasons) {
        public Result {
            steps = List.copyOf(steps);
            stopReasons = stopReasons.isEmpty() ? Set.of()
                    : Collections.unmodifiableSet(EnumSet.copyOf(stopReasons));
        }

        public List<Step> bestPath() {
            if (searchResult.bestForms().isEmpty()) {
                return List.of();
            }
            Map<Integer, Step> byId = new HashMap<>();
            steps.forEach(step -> byId.put(step.formId(), step));
            List<Step> path = new ArrayList<>();
            int id = searchResult.bestForms().get(0).form().id();
            while (id != 0) {
                Step step = byId.get(id);
                path.add(step);
                id = step.parentId();
            }
            Collections.reverse(path);
            return List.copyOf(path);
        }
    }
}
