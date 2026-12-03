package dev.nastiausenko;

import dev.nastiausenko.expression.ExpressionTreePrinter;
import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionParser;
import dev.nastiausenko.lab2.ExpressionOptimizer;
import dev.nastiausenko.lab2.ParallelTreeBuilder;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab5.console.SystemConfigConsole;
import dev.nastiausenko.lab5.graph.OperationGraphBuilder;
import dev.nastiausenko.lab5.model.OperationGraph;
import dev.nastiausenko.lab5.model.PerformanceMetrics;
import dev.nastiausenko.lab5.model.SimulationResult;
import dev.nastiausenko.lab5.model.SystemConfig;
import dev.nastiausenko.lab5.printer.GanttChartPrinter;
import dev.nastiausenko.lab5.printer.OperationGraphPrinter;
import dev.nastiausenko.lab5.printer.PerformanceMetricsPrinter;
import dev.nastiausenko.lab5.scheduler.BasicOperationScheduler;
import dev.nastiausenko.lab5.scheduler.CriticalPathScheduler;
import dev.nastiausenko.lab5.scheduler.OperationScheduler;
import guru.nidi.graphviz.engine.GraphvizException;
import dev.nastiausenko.lab1.lexer.Lexer;
import dev.nastiausenko.lab1.lexer.LexicalError;
import dev.nastiausenko.lab1.lexer.Token;
import dev.nastiausenko.lab1.syntax.SyntaxAnalyzer;
import dev.nastiausenko.lab1.syntax.SyntaxError;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

public class Main {
    private final Lexer lexer = new Lexer();
    private final SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();
    private final ExpressionTreePrinter printer = new ExpressionTreePrinter();
    private final OperationScheduler basicScheduler = new BasicOperationScheduler();
    private final OperationScheduler criticalPathScheduler = new CriticalPathScheduler();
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
            runLab5Graph(parallel);

        } catch (ArithmeticException exception) {
            System.out.println(
                    "\nПомилка оптимізації: " + exception.getMessage()
            );
        }
    }

    private void runLab5Graph(ExpressionNode parallel) {
        try {
            OperationGraph graph = new OperationGraphBuilder().build(parallel);
            OperationGraphPrinter graphPrinter = new OperationGraphPrinter();
            graphPrinter.printTable(graph, System.out);
            printSchedule(graph);
            Path svg = graphPrinter.save(graph, systemConfig, Path.of("build/lab5"));
            System.out.println("\nГраф залежностей збережено: " + svg.toAbsolutePath());
        } catch (IllegalArgumentException exception) {
            System.out.println("Не вдалося побудувати граф операцій: " + exception.getMessage());
        } catch (IOException | GraphvizException exception) {
            System.out.println("Не вдалося зберегти SVG графа: " + exception.getMessage());
            System.out.println("Для візуалізації потрібна команда Graphviz dot у PATH.");
        }
    }

    private void printSchedule(OperationGraph graph) {
        try {
            SimulationResult basic = basicScheduler.schedule(graph, systemConfig);
            SimulationResult criticalPath = criticalPathScheduler.schedule(graph, systemConfig);
            boolean criticalPathFaster = criticalPath.totalTime() < basic.totalTime();
            SimulationResult result = criticalPathFaster ? criticalPath : basic;

            PerformanceMetricsPrinter metricsPrinter = new PerformanceMetricsPrinter();
            metricsPrinter.printComparison(basic.totalTime(), criticalPath.totalTime(), System.out);
            System.out.println("Для діаграми обрано " + (criticalPathFaster
                    ? "розклад за критичним шляхом." : "базовий розклад."));

            new GanttChartPrinter().print(result, System.out);
            metricsPrinter.print(PerformanceMetrics.calculate(graph, result), System.out);
        } catch (IllegalArgumentException exception) {
            System.out.println("\nНе вдалося спланувати виконання: " + exception.getMessage());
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
        DistributiveTransformer.Form best = new DistributiveTransformer().transform(input).bestForm();
        List<String> titles = List.of("Паралельна форма ЛР-2", "Збалансоване дерево ЛР-3", "Обрана форма ЛР-4");
        printer.printSideBySide(titles, List.of(input, balanced, best.root()));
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
