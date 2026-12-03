package dev.nastiausenko;

import dev.nastiausenko.expression.ExpressionTreePrinter;
import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionParser;
import dev.nastiausenko.lab2.ExpressionOptimizer;
import dev.nastiausenko.lab2.ParallelTreeBuilder;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab5.console.SystemConfigConsole;
import dev.nastiausenko.lab5.model.SystemConfig;
import dev.nastiausenko.lab1.lexer.Lexer;
import dev.nastiausenko.lab1.lexer.LexicalError;
import dev.nastiausenko.lab1.lexer.Token;
import dev.nastiausenko.lab1.syntax.SyntaxAnalyzer;
import dev.nastiausenko.lab1.syntax.SyntaxError;

import hu.webarticum.treeprinter.text.AnsiFormat;
import hu.webarticum.treeprinter.text.ConsoleText;

import java.util.*;

public class Main {
    private static final String COMPARISON_FORMAT = "%-28s | %8s | %6s | %12s | %13s";
    private static final AnsiFormat SELECTED_ROW_COLOR = AnsiFormat.BOLD.compose(AnsiFormat.BRIGHT_GREEN);

    private final Lexer lexer = new Lexer();
    private final SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();
    private final ExpressionTreePrinter printer = new ExpressionTreePrinter();
    private SystemConfig systemConfig = new SystemConfig();

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        SystemConfigConsole configConsole = new SystemConfigConsole(System.out);
        System.out.println("ЛР-5: варіант 84");
        configConsole.printHelp();

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("> ");

                if (!scanner.hasNextLine()) {
                    break;
                }

                String input = scanner.nextLine();
                String command = input.trim();

                if (command.equals("exit")) {
                    break;
                }

                if (command.equals(":config")) {
                    systemConfig = configConsole.configure(scanner, systemConfig);
                } else if (command.equals(":system")) {
                    configConsole.printConfig(systemConfig);
                } else if (command.equals(":reset")) {
                    systemConfig = new SystemConfig();
                    System.out.println("Відновлено конфігурацію варіанта 84.");
                    configConsole.printConfig(systemConfig);
                } else if (command.equals(":help")) {
                    configConsole.printHelp();
                } else if (command.startsWith(":")) {
                    System.out.println("Невідома команда. Введіть :help для перегляду команд.");
                } else if (!input.isBlank()) {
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

            ExpressionNode balanced = runLab3(parallel);
            runLab4(parallel, balanced);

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
        return new ParallelTreeBuilder().build(optimized.copy());
    }

    private ExpressionNode runLab3(ExpressionNode input) {
        return new CommutativeTransformer().transform(input).balancedRoot();
    }

    private void runLab4(ExpressionNode input, ExpressionNode balanced) {
        DistributiveTransformer.Result result = new DistributiveTransformer().transform(input);
        printLab4(input, balanced, result);
    }

    private void printLab4(ExpressionNode input, ExpressionNode balanced, DistributiveTransformer.Result result) {
        List<DistributiveTransformer.Form> forms = result.forms();
        DistributiveTransformer.Form best = result.bestForm();
        int bestIndex = forms.indexOf(best);

        System.out.println("\nЛР-4. Дистрибутивний закон");
        System.out.println("Паралельна форма ЛР-2: " + input.toInfixString());
        System.out.println("\nЗнайдено еквівалентних форм: " + forms.size());

        if (result.truncated()) {
            System.out.println("Досягнуто встановленого обмеження кількості форм.");
        }

        printDistributiveForms(forms, bestIndex);
        int bestNumber = bestIndex + 1;

        System.out.println("\nОбрана форма: " + bestNumber);
        System.out.println("Вираз: " + best.root().toInfixString());

        if (bestNumber == 1) {
            System.out.println("Початкова форма є найкращою серед знайдених.");
        }

        List<String> titles = List.of("Паралельна форма ЛР-2", "Збалансоване дерево ЛР-3", "Обрана форма ЛР-4");
        List<ExpressionNode> roots = List.of(input, balanced, best.root());

        printer.printSideBySide(titles, roots);
        printComparison("Порівняння дерев:", "Етап", titles, roots, -1);
    }

    private void printDistributiveForms(List<DistributiveTransformer.Form> forms, int selectedIndex) {
        List<String> titles = new ArrayList<>();
        List<ExpressionNode> roots = new ArrayList<>();

        System.out.println();
        printer.printTransformationLegend();

        for (int i = 0; i < forms.size(); i++) {
            DistributiveTransformer.Form form = forms.get(i);
            String title = "Форма " + (i + 1);

            titles.add(title);
            roots.add(form.root());

            printer.printDistributiveForm(title, form, forms);
        }

        printComparison("Порівняння еквівалентних форм:", "Форма", titles, roots, selectedIndex);
    }

    private void printComparison(String title, String firstColumn, List<String> stages,
                                 List<ExpressionNode> roots, int selectedIndex) {
        String header = String.format(COMPARISON_FORMAT, firstColumn, "Операції", "Яруси", "Макс. ширина", "Дисбаланс ваг");

        System.out.println("\n" + title);
        System.out.println(header);
        System.out.println("-".repeat(header.length()));

        for (int i = 0; i < roots.size(); i++) {
            ExpressionNode root = roots.get(i);

            String row = String.format(
                    COMPARISON_FORMAT,
                    stages.get(i),
                    root.getOperationCount(),
                    root.getHeight(),
                    root.getWidth(),
                    root.getWeightImbalance()
            );

            if (i == selectedIndex) {
                row = ConsoleText.of(row + "  ← обрана").format(SELECTED_ROW_COLOR).ansi();
            }

            System.out.println(row);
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
