package dev.nastiausenko;

import dev.nastiausenko.expression.CommutativeTransformer;
import dev.nastiausenko.expression.EquivalentFormsGenerator;
import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionOptimizer;
import dev.nastiausenko.expression.ExpressionParser;
import dev.nastiausenko.expression.ExpressionTreePrinter;
import dev.nastiausenko.expression.ParallelTreeBuilder;
import dev.nastiausenko.lexer.Lexer;
import dev.nastiausenko.lexer.LexicalError;
import dev.nastiausenko.lexer.Token;
import dev.nastiausenko.syntax.SyntaxAnalyzer;
import dev.nastiausenko.syntax.SyntaxError;

import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        boolean detailed = List.of(args).contains("--details");

        Lexer lexer = new Lexer();
        SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();

        while (true) {
            System.out.print("> ");
            if (!scanner.hasNextLine()) {
                break;
            }

            String input = scanner.nextLine();
            if (input.equals("exit")) {
                break;
            }

            if (input.isBlank()) {
                continue;
            }

            List<Token> tokens = runLab1(input, lexer, syntaxAnalyzer);
            if (tokens != null) {
                processExpression(tokens, detailed);
            }
        }

        scanner.close();
    }

    private static List<Token> runLab1(String input, Lexer lexer, SyntaxAnalyzer analyzer) {
        List<Token> tokens = lexer.tokenize(input);
        List<LexicalError> lexicalErrors = lexer.getErrors();
        List<SyntaxError> syntaxErrors = analyzer.analyze(tokens);
        if (!lexicalErrors.isEmpty() || !syntaxErrors.isEmpty()) {
            printErrors(input, lexicalErrors, syntaxErrors);
            return null;
        }
        return tokens;
    }

    private static void processExpression(List<Token> tokens, boolean detailed) {
        try {
            ExpressionTreePrinter printer = new ExpressionTreePrinter();
            ExpressionNode root = new ExpressionParser(tokens).parse();
            ExpressionNode parallel = runLab2(root, printer, detailed);
            runLab3(parallel, printer, detailed);
        } catch (ArithmeticException exception) {
            System.out.println("\nПомилка оптимізації: " + exception.getMessage());
        }
    }

    private static ExpressionNode runLab2(ExpressionNode root, ExpressionTreePrinter printer, boolean detailed) {
        ExpressionNode optimized = new ExpressionOptimizer().optimize(root.copy());
        ExpressionNode parallel = new ParallelTreeBuilder().build(optimized.copy());
        if (detailed) {
            printLab2(root, optimized, parallel, printer);
        }
        return parallel;
    }

    private static void printLab2(ExpressionNode root, ExpressionNode optimized,
                                  ExpressionNode parallel, ExpressionTreePrinter printer) {
        printer.printLegend();
        System.out.println("\nЛР-2. Побудова паралельної форми");
        printer.printSideBySide(List.of("Початкове дерево", "Оптимізоване дерево", "Паралельна форма ЛР-2"),
                List.of(root, optimized, parallel));
    }

    private static void runLab3(ExpressionNode input, ExpressionTreePrinter printer, boolean detailed) {
        var result = new CommutativeTransformer().transform(input);
        printLab3(input, result, printer, detailed);
        if (detailed) {
            printEquivalentForms(result.balancedRoot());
        }
    }

    private static void printLab3(ExpressionNode input, CommutativeTransformer.Result result,
                                  ExpressionTreePrinter printer, boolean detailed) {
        System.out.println("\nЛР-3. Комутативний закон");
        System.out.println("Паралельна форма ЛР-2: " + input.toInfixString());
        System.out.println("\nВиділення термів і визначення ваг (кількість операцій):");
        printTermGroups(result.groups(), input, false);
        System.out.println("Сортування за спаданням ваги:");
        printTermGroups(result.groups(), input, true);
        System.out.println("Терми за спаданням ваги: " + result.sortedRoot().toInfixString());
        System.out.println("\nПерестановка та перегрупування термів:");
        System.out.println("Збалансована форма: " + result.balancedRoot().toInfixString());
        List<ExpressionNode> branches = result.balancedRoot().getChildren();
        if (branches.size() == 2) {
            System.out.println("Ваги гілок кореня: " + branches.get(0).getOperationCount()
                    + " і " + branches.get(1).getOperationCount());
        }
        List<ExpressionNode> roots = List.of(input, result.sortedRoot(), result.balancedRoot());
        printer.printSideBySide(List.of("Паралельна форма ЛР-2", "Терми за вагою", "Збалансоване дерево ЛР-3"),
                roots, detailed);
        printComparison(List.of("Паралельна форма ЛР-2", "Терми за вагою", "Після балансування (ЛР-3)"), roots);
    }

    private static void printTermGroups(List<CommutativeTransformer.TermGroup> groups,
                                        ExpressionNode input, boolean sorted) {
        if (groups.isEmpty()) {
            System.out.println("  " + input.toInfixString() + " [" + input.getOperationCount() + "]");
            return;
        }
        for (int i = 0; i < groups.size(); i++) {
            var group = groups.get(i);
            String label = groups.size() == 1 ? "  " : "  Група " + (i + 1) + " — " + group.expression() + ": ";
            List<CommutativeTransformer.Term> terms = sorted ? group.sortedTerms() : group.terms();
            System.out.println(label + String.join("; ", terms.stream()
                    .map(term -> term.expression() + " [" + term.weight() + "]").toList()));
        }
    }

    private static void printEquivalentForms(ExpressionNode balanced) {
        var result = new EquivalentFormsGenerator().generate(balanced);
        System.out.println("\nМножина еквівалентних форм: " + result.forms().size());
        for (int i = 0; i < result.forms().size(); i++) {
            System.out.println("Форма " + (i + 1) + ": " + result.forms().get(i).toInfixString());
        }
        if (result.truncated()) {
            System.out.println("Пошук обмежено: показано частину множини (до 12 форм, до 10000 спроб).");
        }
    }

    private static void printComparison(List<String> stages, List<ExpressionNode> roots) {
        System.out.println("\nПорівняння дерев:");
        System.out.printf("%-28s | %8s | %6s | %12s | %13s%n",
                "Етап", "Операції", "Яруси", "Макс. ширина", "Дисбаланс ваг");
        System.out.println("-".repeat(83));
        for (int i = 0; i < stages.size(); i++) {
            ExpressionNode root = roots.get(i);
            System.out.printf("%-28s | %8d | %6d | %12d | %13d%n", stages.get(i),
                    root.getOperationCount(), root.getHeight(), root.getWidth(), root.getWeightImbalance());
        }
    }

    private static void printErrors(String expression, List<LexicalError> lexicalErrors, List<SyntaxError> syntaxErrors) {
        System.out.println("\nПомилки:");
        System.out.println(expression);

        for (int i = 0; i <= expression.length(); i++) {
            if (hasLexicalErrorAtPosition(lexicalErrors, i) || hasSyntaxErrorAtPosition(syntaxErrors, i)) {
                System.out.print("^");
            } else {
                System.out.print(" ");
            }
        }

        System.out.println();

        int errorNumber = 1;

        for (LexicalError error : lexicalErrors) {
            System.out.println(errorNumber++ + ". Лексична помилка, позиція " + error.position()
                    + ": " + error.error());
        }

        for (SyntaxError error : syntaxErrors) {
            System.out.println(errorNumber++ + ". Синтаксична помилка, позиція " + error.getPosition()
                    + ": " + error.getError());
        }
    }

    private static boolean hasLexicalErrorAtPosition(List<LexicalError> errors, int position) {
        for (LexicalError error : errors) {
            if (error.position() == position) {
                return true;
            }
        }

        return false;
    }

    private static boolean hasSyntaxErrorAtPosition(List<SyntaxError> errors, int position) {
        for (SyntaxError error : errors) {
            if (error.getPosition() == position) {
                return true;
            }
        }

        return false;
    }
}
