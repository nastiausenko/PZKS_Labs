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
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.console.printer.GanttChartPrinter;
import dev.nastiausenko.lab5.console.printer.OperationGraphPrinter;
import dev.nastiausenko.lab5.console.printer.PerformanceMetricsPrinter;
import dev.nastiausenko.lab5.console.printer.PerformanceMetricsPrinter.FormSimulation;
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
import java.net.URISyntaxException;
import java.nio.file.Files;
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
                } else if (command.matches(":config\\s+.*")) {
                    configConsole.edit(command, systemConfig);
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
            ExpressionNode distributive = runLab4(parallel);
            List<String> titles = List.of("Паралельна форма ЛР-2", "Збалансоване дерево ЛР-3", "Обрана форма ЛР-4");
            printer.printSideBySide(titles, List.of(parallel, balanced, distributive));
            runLab5Graph(parallel, balanced, distributive);

        } catch (ArithmeticException exception) {
            System.out.println(
                    "\nПомилка оптимізації: " + exception.getMessage()
            );
        }
    }

    private void runLab5Graph(ExpressionNode parallel, ExpressionNode balanced, ExpressionNode distributive) {
        try {
            OperationGraphBuilder graphBuilder = new OperationGraphBuilder();
            OperationGraph graph = graphBuilder.build(parallel);
            OperationGraphPrinter graphPrinter = new OperationGraphPrinter();
            graphPrinter.printTable(graph, System.out);

            PerformanceMetricsPrinter metricsPrinter = new PerformanceMetricsPrinter();
            FormSimulation lab2 = simulateForm("ЛР-2", graph);
            if (lab2.result() != null) {
                printSchedule(graph, lab2.result(), metricsPrinter);
            }
            FormSimulation lab3 = simulateForm("ЛР-3", graphBuilder.build(balanced));
            FormSimulation lab4 = simulateForm("ЛР-4", graphBuilder.build(distributive));
            metricsPrinter.printFormComparison(List.of(lab2, lab3, lab4), systemConfig, System.out);

            Path svg = graphPrinter.save(graph, systemConfig, graphOutputDirectory());
            System.out.println("\nГраф залежностей збережено: " + svg.toAbsolutePath());
        } catch (IllegalArgumentException exception) {
            System.out.println("Не вдалося побудувати граф операцій: " + exception.getMessage());
        } catch (IOException | GraphvizException exception) {
            System.out.println("Не вдалося зберегти SVG графа: " + exception.getMessage());
            System.out.println("Для візуалізації потрібна команда Graphviz dot у PATH.");
        }
    }

    private Path graphOutputDirectory() throws IOException {
        Path output = Path.of("build", "lab5");
        var source = Main.class.getProtectionDomain().getCodeSource();
        if (source != null && "file".equals(source.getLocation().getProtocol())) {
            Path location;
            try {
                location = Path.of(source.getLocation().toURI());
            } catch (URISyntaxException exception) {
                throw new IOException("Не вдалося визначити шлях до модуля pzks-lab1.", exception);
            }
            for (Path directory = location; directory != null; directory = directory.getParent()) {
                if (isGradleProject(directory)) {
                    return directory.resolve(output);
                }
            }
        }

        Path module = Path.of("pzks-lab1");
        return isGradleProject(module) ? module.resolve(output) : output;
    }

    private boolean isGradleProject(Path directory) {
        return Files.isRegularFile(directory.resolve("settings.gradle"))
                && Files.isRegularFile(directory.resolve("build.gradle"));
    }

    private FormSimulation simulateForm(String lab, OperationGraph graph) {
        try {
            SimulationResult result = criticalPathScheduler.schedule(graph, systemConfig);
            return new FormSimulation(lab, graph, result, null);
        } catch (IllegalArgumentException exception) {
            return new FormSimulation(lab, graph, null, exception.getMessage());
        }
    }

    private void printSchedule(OperationGraph graph, SimulationResult criticalPath,
                               PerformanceMetricsPrinter metricsPrinter) {
        SimulationResult basic = basicScheduler.schedule(graph, systemConfig);
        boolean criticalPathFaster = criticalPath.totalTime() < basic.totalTime();
        SimulationResult result = criticalPathFaster ? criticalPath : basic;

        metricsPrinter.printComparison(basic.totalTime(), criticalPath.totalTime(), System.out);
        System.out.println("Для діаграми обрано " + (criticalPathFaster
                ? "розклад за критичним шляхом." : "базовий розклад."));

        new GanttChartPrinter().print(result, System.out);
        metricsPrinter.print(PerformanceMetrics.calculate(graph, result), System.out);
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

    private ExpressionNode runLab4(ExpressionNode input) {
        return new DistributiveTransformer().transform(input).bestForm().root();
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
