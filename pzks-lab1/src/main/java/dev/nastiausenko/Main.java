package dev.nastiausenko;

import dev.nastiausenko.expression.ExpressionTreePrinter;
import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionParser;
import dev.nastiausenko.lab2.ExpressionOptimizer;
import dev.nastiausenko.lab2.ParallelTreeBuilder;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab3.EquivalentFormsGenerator;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab1.lexer.Lexer;
import dev.nastiausenko.lab1.lexer.LexicalError;
import dev.nastiausenko.lab1.lexer.Token;
import dev.nastiausenko.lab1.syntax.SyntaxAnalyzer;
import dev.nastiausenko.lab1.syntax.SyntaxError;

import java.util.*;
import java.util.stream.IntStream;

public class Main {
    private static final String COMPARISON_FORMAT = "%-28s | %8s | %6s | %12s | %13s";

    private final Lexer lexer = new Lexer();
    private final SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();
    private final ExpressionTreePrinter printer = new ExpressionTreePrinter();

    private final boolean detailed;

    public Main(boolean detailed) {
        this.detailed = detailed;
    }

    public static void main(String[] args) {
        boolean detailed = List.of(args).contains("--details");
        new Main(detailed).run();
    }

    private void run() {
        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("> ");

                if (!scanner.hasNextLine()) {
                    break;
                }

                String input = scanner.nextLine();

                if (input.equals("exit")) {
                    break;
                }

                if (!input.isBlank()) {
                    processExpression(input);
                }
            }
        }
    }

    private void processExpression(String input) {
        List<Token> tokens = runLab1(input);

        if (tokens == null) {
            return;
        }

        try {
            ExpressionNode root = new ExpressionParser(tokens).parse();
            ExpressionNode parallel = runLab2(root);

            runLab3(parallel);
            runLab4(parallel);

        } catch (ArithmeticException exception) {
            System.out.println(
                    "\nПомилка оптимізації: " + exception.getMessage()
            );
        }
    }

    private List<Token> runLab1(String input) {
        List<Token> tokens = lexer.tokenize(input);
        List<LexicalError> lexicalErrors = lexer.getErrors();
        List<SyntaxError> syntaxErrors = syntaxAnalyzer.analyze(tokens);

        if (!lexicalErrors.isEmpty() || !syntaxErrors.isEmpty()) {
            printErrors(input, lexicalErrors, syntaxErrors);
            return null;
        }

        return tokens;
    }

    private ExpressionNode runLab2(ExpressionNode root) {
        ExpressionNode optimized = new ExpressionOptimizer().optimize(root.copy());
        ExpressionNode parallel = new ParallelTreeBuilder().build(optimized.copy());

        if (detailed) {
            printer.printLegend();
            System.out.println("\nЛР-2. Побудова паралельної форми");

            printer.printSideBySide(
                    List.of("Початкове дерево", "Оптимізоване дерево", "Паралельна форма ЛР-2"),
                    List.of(root, optimized, parallel)
            );
        }

        return parallel;
    }

    private void runLab3(ExpressionNode input) {
        CommutativeTransformer.Result result = new CommutativeTransformer().transform(input);

        printLab3(input, result);

        if (detailed) {
            printEquivalentForms(result.balancedRoot());
        }
    }

    private void printLab3(ExpressionNode input, CommutativeTransformer.Result result) {
        ExpressionNode sorted = result.sortedRoot();
        ExpressionNode balanced = result.balancedRoot();

        System.out.println("\nЛР-3. Комутативний закон");
        System.out.println("Паралельна форма ЛР-2: " + input.toInfixString());

        System.out.println("\nВиділення термів і визначення ваг:");
        printer.printTermGroups(result.groups(), input, false);

        System.out.println("Сортування за спаданням ваги:");
        printer.printTermGroups(result.groups(), input, true);

        System.out.println("Терми за спаданням ваги: " + sorted.toInfixString());

        System.out.println("\nПерестановка та перегрупування термів:");
        System.out.println("Збалансована форма: " + balanced.toInfixString());

        printRootWeights(balanced);

        List<String> titles = List.of("Паралельна форма ЛР-2", "Терми за вагою", "Збалансоване дерево ЛР-3");

        List<ExpressionNode> roots = List.of(input, sorted, balanced);

        printer.printSideBySide(titles, roots, detailed);
        printComparison(titles, roots);
    }

    private void printRootWeights(ExpressionNode root) {
        List<ExpressionNode> children = root.getChildren();

        if (children.size() == 2) {
            System.out.printf(
                    "Ваги гілок кореня: %d і %d%n",
                    children.get(0).getOperationCount(),
                    children.get(1).getOperationCount()
            );
        }
    }

    private void printEquivalentForms(ExpressionNode root) {
        EquivalentFormsGenerator.Result result = new EquivalentFormsGenerator().generate(root);
        List<ExpressionNode> forms = result.forms();

        System.out.println("\nЗгенеровано еквівалентних форм: " + forms.size());

        for (int i = 0; i < forms.size(); i++) {
            System.out.printf("Форма %d: %s%n", i + 1, forms.get(i).toInfixString());
        }

        if (result.truncated()) {
            System.out.println("Пошук обмежено: показано частину множини форм.");
        }
    }

    private void runLab4(ExpressionNode input) {
        DistributiveTransformer.Result result = new DistributiveTransformer().transform(input);
        printLab4(input, result);
    }

    private void printLab4(ExpressionNode input, DistributiveTransformer.Result result) {
        List<DistributiveTransformer.Form> forms = result.forms();

        System.out.println("\nЛР-4. Дистрибутивний закон");
        System.out.println("Паралельна форма ЛР-2: " + input.toInfixString());
        System.out.println("\nЗнайдено еквівалентних форм: " + forms.size());

        if (result.truncated()) {
            System.out.println("Пошук обмежено: отримано частину множини форм.");
        }

        printDistributiveForms(forms);

        DistributiveTransformer.Form best = result.bestForm();
        int bestNumber = forms.indexOf(best) + 1;

        System.out.println("\nОбрана форма: " + bestNumber);
        System.out.println("Вираз: " + best.root().toInfixString());

        if (bestNumber == 1) {
            System.out.println("Початкова форма є найкращою серед знайдених.");

            printer.printSideBySide(List.of("Обрана форма ЛР-4"), List.of(best.root()), detailed);
            return;
        }

        List<String> titles = List.of("Паралельна форма ЛР-2", "Обрана форма ЛР-4");
        List<ExpressionNode> roots = List.of(input, best.root());

        printer.printSideBySide(titles, roots, detailed);
        printComparison(titles, roots);
    }

    private void printDistributiveForms(List<DistributiveTransformer.Form> forms) {
        List<String> titles = new ArrayList<>();
        List<ExpressionNode> roots = new ArrayList<>();

        System.out.println();

        for (int i = 0; i < forms.size(); i++) {
            DistributiveTransformer.Form form = forms.get(i);
            String title = "Форма " + (i + 1);

            titles.add(title);
            roots.add(form.root());

            System.out.println(title + ": " + form.root().toInfixString());

            if (form.parentIndex() >= 0) {
                System.out.printf("  Отримано з форми %d: %s%n", form.parentIndex() + 1, form.rule());
            }
        }

        printComparison("Порівняння еквівалентних форм:", "Форма", titles, roots);
    }

    private void printComparison(List<String> stages, List<ExpressionNode> roots) {
        printComparison("Порівняння дерев:", "Етап", stages, roots);
    }

    private void printComparison(String title, String firstColumn, List<String> stages, List<ExpressionNode> roots) {
        String header = String.format(COMPARISON_FORMAT, firstColumn, "Операції", "Яруси", "Макс. ширина", "Дисбаланс ваг");

        System.out.println("\n" + title);
        System.out.println(header);
        System.out.println("-".repeat(header.length()));

        for (int i = 0; i < roots.size(); i++) {
            ExpressionNode root = roots.get(i);

            System.out.printf(
                    COMPARISON_FORMAT + "%n",
                    stages.get(i),
                    root.getOperationCount(),
                    root.getHeight(),
                    root.getWidth(),
                    root.getWeightImbalance()
            );
        }
    }

    private void printErrors(String expression, List<LexicalError> lexicalErrors, List<SyntaxError> syntaxErrors) {
        Set<Integer> positions = new HashSet<>();

        lexicalErrors.forEach(error -> positions.add(error.position()));
        syntaxErrors.forEach(error -> positions.add(error.getPosition()));

        System.out.println("\nПомилки:");
        System.out.println(expression);

        for (int i = 0; i <= expression.length(); i++) {
            System.out.print(positions.contains(i) ? '^' : ' ');
        }

        System.out.println();

        int number = 1;

        for (LexicalError error : lexicalErrors) {
            System.out.printf(
                    "%d. Лексична помилка, позиція %d: %s%n",
                    number++,
                    error.position(),
                    error.error()
            );
        }

        for (SyntaxError error : syntaxErrors) {
            System.out.printf(
                    "%d. Синтаксична помилка, позиція %d: %s%n",
                    number++,
                    error.getPosition(),
                    error.getError()
            );
        }
    }
}