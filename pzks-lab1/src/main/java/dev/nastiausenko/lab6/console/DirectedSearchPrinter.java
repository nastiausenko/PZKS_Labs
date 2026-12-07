package dev.nastiausenko.lab6.console;

import dev.nastiausenko.console.ConsoleLayout;
import dev.nastiausenko.console.ConsoleStyle;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.console.SystemConfigConsole;
import dev.nastiausenko.lab6.DirectedFormSearch;
import dev.nastiausenko.lab6.FormEvaluation;
import dev.nastiausenko.lab6.FormSearchResult;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static dev.nastiausenko.console.ConsoleFormat.*;

public final class DirectedSearchPrinter {
    private final ConsoleStyle style = new ConsoleStyle();
    private final ConsoleLayout layout = new ConsoleLayout(style);

    public void print(DirectedFormSearch.Result result, SystemConfig config, PrintStream out) {
        style.heading("Направлений пошук графів для заданої ПКС", out);
        out.println("Початок: ЛР-2 · перетворення: комутативні, асоціативні та дистрибутивні.");
        out.println("Пріоритет: критичний шлях, місткість блоків і конкуренція за ресурси.");
        out.println("Кожна восьма перевірка досліджує близьку альтернативу, щоб уникнути застою.");
        new SystemConfigConsole(out).printConfig(config);
        out.println();
        layout.keyValues("Обсяг направленого пошуку", List.of(
                List.of("Унікальних кандидатів", Integer.toString(result.generatedForms())),
                List.of("Промодельовано", Integer.toString(result.searchResult().evaluations().size())),
                List.of("Розгорнуто форм", Integer.toString(result.expandedForms())),
                List.of("Спроб перетворення", Integer.toString(result.attempts())),
                List.of("Вилучено повторів", Integer.toString(result.duplicates())),
                List.of("У черзі без моделювання", Integer.toString(result.pendingForms())))).forEach(out::println);

        if (!result.stopReasons().isEmpty()) {
            String limits = result.stopReasons().stream().map(DirectedFormSearch.StopReason::label)
                    .collect(Collectors.joining(", "));
            out.println(style.apply("\nДосягнуто обмежень: " + limits + ".", ConsoleStyle.WARNING));
        }
        out.println("Евристичний результат: найкраща серед промодельованих форм.");

        FormSearchResult search = result.searchResult();
        if (search.bestForms().isEmpty()) {
            out.println(style.apply("Немає успішно промодельованих форм.", ConsoleStyle.ERROR));
            search.evaluations().stream().filter(evaluation -> !evaluation.successful())
                    .map(FormEvaluation::error).distinct().forEach(out::println);
            return;
        }

        FormEvaluation best = search.bestForms().get(0);
        style.heading("Найкраща форма направленого пошуку · " + best.form().label(), out);
        out.println(best.form().expression());
        out.println("Форм із мінімальним Tp: " + search.bestForms().size());
        layout.printTable(List.of("Форма", "Операцій", "T1", "Tp", "S", "η"), List.of(
                metricRow("ЛР-2", search.evaluations().get(0)),
                metricRow(best.form().label(), best).stream()
                        .map(cell -> style.apply(cell, ConsoleStyle.BEST)).toList()), 1, out);

        Map<Integer, FormEvaluation> byId = search.evaluations().stream()
                .collect(Collectors.toMap(evaluation -> evaluation.form().id(), Function.identity()));
        style.heading("Шлях отримання обраної форми", out);
        for (DirectedFormSearch.Step step : result.bestPath()) {
            FormEvaluation evaluation = byId.get(step.formId());
            String prefix = step.parentId() == 0 ? "D" + step.formId()
                    : "D" + step.parentId() + " → D" + step.formId();
            String location = step.path().isEmpty() ? "корінь" : step.path().toString();
            out.println(prefix + " · " + step.rule() + " · вузол: " + location);
            out.println("  " + evaluation.form().expression());
            out.println("  Оцінка: " + estimateText(step) + "; фактичний Tp = "
                    + (evaluation.successful() ? evaluation.metrics().parallelTime() : UNDEFINED));
        }
        out.println("Шлях вузла: індекси дітей від 0. Оцінка визначає порядок пошуку, а не доводить оптимальність.");
    }

    public void printComparison(FormSearchResult exhaustive, DirectedFormSearch.Result directed, PrintStream out) {
        style.heading("Порівняння способів пошуку", out);
        layout.printTable(List.of("Спосіб", "Моделювань", "Форма", "Операцій", "T1", "Tp", "S", "η"), List.of(
                comparisonRow("Перебір множини ЛР-2–4", exhaustive),
                comparisonRow("Направлений пошук", directed.searchResult())), 3, out);
        out.println("Перебір оцінює зібрані форми ЛР-2–4; направлений пошук генерує й поєднує перетворення під час роботи.");
        out.println("За лімітів жоден із результатів не гарантує мінімуму серед усіх еквівалентних виразів.");
    }

    private List<String> comparisonRow(String title, FormSearchResult result) {
        List<String> row = new ArrayList<>(List.of(title, Integer.toString(result.evaluations().size())));
        row.addAll(result.bestForms().isEmpty()
                ? List.of(UNDEFINED, UNDEFINED, UNDEFINED, UNDEFINED, UNDEFINED, UNDEFINED)
                : metricRow(result.bestForms().get(0).form().label(), result.bestForms().get(0)));
        return row;
    }

    private List<String> metricRow(String label, FormEvaluation evaluation) {
        if (!evaluation.successful()) {
            return List.of(label, Integer.toString(evaluation.graph().operations().size()),
                    UNDEFINED, UNDEFINED, UNDEFINED, UNDEFINED);
        }
        return List.of(label, Integer.toString(evaluation.graph().operations().size()),
                Long.toString(evaluation.metrics().sequentialTime()),
                Long.toString(evaluation.metrics().parallelTime()), speedup(evaluation.metrics().speedup()),
                percent(evaluation.metrics().efficiency()));
    }

    private String estimateText(DirectedFormSearch.Step step) {
        return step.estimate().schedulable() ? "нижня межа " + step.estimate().lowerBound()
                + ", прогноз " + step.estimate().estimatedTime() : "немає потрібного блока";
    }
}
