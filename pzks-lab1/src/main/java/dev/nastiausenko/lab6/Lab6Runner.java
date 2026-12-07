package dev.nastiausenko.lab6;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab6.console.FormComparisonPrinter;
import dev.nastiausenko.lab6.console.DirectedSearchPrinter;

import java.io.PrintStream;
import java.util.Objects;

public class Lab6Runner {
    private final ExpressionFormCollector collector = new ExpressionFormCollector();
    private final ExhaustiveFormSearch search = new ExhaustiveFormSearch();
    private final FormComparisonPrinter printer = new FormComparisonPrinter();
    private final DirectedFormSearch directedSearch = new DirectedFormSearch();
    private final DirectedSearchPrinter directedPrinter = new DirectedSearchPrinter();

    public FormSearchResult run(ExpressionNode parallel, CommutativeTransformer.Result lab3Result,
                                DistributiveTransformer.Result lab4Result, SystemConfig config, PrintStream out) {
        Objects.requireNonNull(config, "Конфігурацію системи не задано");
        Objects.requireNonNull(out, "Потік виведення не задано");

        ExpressionFormCollector.Result collected = collector.collect(parallel, lab3Result, lab4Result);
        FormSearchResult result = search.search(collected, config);
        printer.print(collected, result, config, out);

        return result;
    }

    public DirectedFormSearch.Result runDirected(ExpressionNode parallel, SystemConfig config, PrintStream out) {
        Objects.requireNonNull(out, "Потік виведення не задано");
        DirectedFormSearch.Result result = directedSearch.search(parallel, config);
        directedPrinter.print(result, config, out);
        return result;
    }

    public Comparison compare(ExpressionNode parallel, CommutativeTransformer.Result lab3Result,
                              DistributiveTransformer.Result lab4Result, SystemConfig config, PrintStream out) {
        FormSearchResult exhaustive = run(parallel, lab3Result, lab4Result, config, out);
        DirectedFormSearch.Result directed = runDirected(parallel, config, out);
        directedPrinter.printComparison(exhaustive, directed, out);
        return new Comparison(exhaustive, directed);
    }

    public record Comparison(FormSearchResult exhaustive, DirectedFormSearch.Result directed) {
        public FormSearchResult selectedResult() {
            FormSearchResult other = directed.searchResult();
            if (other.bestForms().isEmpty()) {
                return exhaustive;
            }
            return exhaustive.bestForms().isEmpty() || FormSearchResult.BY_PERFORMANCE.compare(
                    other.bestForms().get(0), exhaustive.bestForms().get(0)) < 0 ? other : exhaustive;
        }
    }
}
