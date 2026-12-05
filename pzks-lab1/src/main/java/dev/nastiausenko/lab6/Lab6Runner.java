package dev.nastiausenko.lab6;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab6.console.FormComparisonPrinter;

import java.io.PrintStream;
import java.util.Objects;

public class Lab6Runner {
    private final ExpressionFormCollector collector = new ExpressionFormCollector();
    private final ExhaustiveFormSearch search = new ExhaustiveFormSearch();
    private final FormComparisonPrinter printer = new FormComparisonPrinter();

    public FormSearchResult run(ExpressionNode parallel, CommutativeTransformer.Result lab3Result,
                                DistributiveTransformer.Result lab4Result, SystemConfig config, PrintStream out) {
        Objects.requireNonNull(config, "Конфігурацію системи не задано");
        Objects.requireNonNull(out, "Потік виведення не задано");

        ExpressionFormCollector.Result collected = collector.collect(parallel, lab3Result, lab4Result);
        FormSearchResult result = search.search(collected, config);
        printer.print(collected, result, config, out);

        return result;
    }
}
