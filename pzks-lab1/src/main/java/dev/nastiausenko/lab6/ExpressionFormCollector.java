package dev.nastiausenko.lab6;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.lab1.lexer.TokenType;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ExpressionFormCollector {
    public Result collect(ExpressionNode parallel, CommutativeTransformer.Result lab3Result,
                          DistributiveTransformer.Result lab4Result) {
        Objects.requireNonNull(parallel, "Паралельну форму ЛР-2 не задано");
        Objects.requireNonNull(lab3Result, "Результат ЛР-3 не задано");
        Objects.requireNonNull(lab4Result, "Результат ЛР-4 не задано");

        Map<Structure, CollectedForm> unique = new LinkedHashMap<>();
        add(unique, parallel, FormSource.LAB2_PARALLEL);
        add(unique, lab3Result.sortedRoot(), FormSource.LAB3_SORTED);
        add(unique, lab3Result.balancedRoot(), FormSource.LAB3_BALANCED);

        for (CommutativeTransformer.Form form : lab3Result.forms()) {
            add(unique, form.root(), FormSource.LAB3_GENERATED);
        }

        add(unique, lab4Result.bestForm().root(), FormSource.LAB4_BEST);

        for (DistributiveTransformer.Form form : lab4Result.forms()) {
            add(unique, form.root(), FormSource.LAB4_GENERATED);
        }

        List<ExpressionForm> forms = new ArrayList<>(unique.size());
        for (CollectedForm form : unique.values()) {
            forms.add(new ExpressionForm(forms.size() + 1, form.sources(), form.root()));
        }

        return new Result(forms, lab3Result.truncated(), lab4Result.truncated());
    }

    private void add(Map<Structure, CollectedForm> unique, ExpressionNode root, FormSource source) {
        CollectedForm form = unique.computeIfAbsent(Structure.of(root),
                key -> new CollectedForm(root, EnumSet.noneOf(FormSource.class)));
        form.sources().add(source);
    }

    private record CollectedForm(ExpressionNode root, EnumSet<FormSource> sources) { }

    private record Structure(TokenType type, String value, List<Structure> children) {
        private static Structure of(ExpressionNode node) {
            return new Structure(node.getType(), node.getValue(),
                    node.getChildren().stream().map(Structure::of).toList());
        }
    }

    public record Result(List<ExpressionForm> forms, boolean lab3Truncated, boolean lab4Truncated) {
        public Result {
            forms = List.copyOf(forms);
        }

        public boolean truncated() {
            return lab3Truncated || lab4Truncated;
        }
    }
}
